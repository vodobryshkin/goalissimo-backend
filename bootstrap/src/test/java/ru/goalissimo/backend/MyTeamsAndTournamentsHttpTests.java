package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class MyTeamsAndTournamentsHttpTests {

    private static final String TEAMS = "/api/v1/teams/mine";
    private static final String TOURNAMENTS = "/api/v1/tournaments/mine";
    private static final String TEAM_PARAM = "team";
    private static final String TOTAL_ELEMENTS = "$.totalElements";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final TournamentScheduleFixture fixture;

    @Autowired
    MyTeamsAndTournamentsHttpTests(
            MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer,
            TournamentDrawInPort draws, TournamentStadiumsInPort stadiums
    ) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.fixture = new TournamentScheduleFixture(jdbc, draws, stadiums);
    }

    @Test
    void lists_current_teams_once_and_ignores_pending_coach_requests() throws Exception {
        final long member = fixture.user("my-teams-member");
        final long coach = createCoach(member);
        final long player = createPlayer(member);
        final long shared = fixture.team("Альфа");
        final long coached = fixture.team("Бета");
        long playing = fixture.team("Гамма");
        final String logo = "https://example.org/team-logo.png";
        jdbc.sql("UPDATE teams SET logo_link = :logo WHERE team_id = :team")
                .param("logo", logo).param(TEAM_PARAM, shared).update();
        addToRoster(shared, player);
        addToRoster(playing, player);
        confirm(coach, shared);
        confirm(coach, coached);
        long pending = fixture.team("Дельта");
        jdbc.sql("INSERT INTO coach_team_requests (coach_id, team_id) VALUES (:coach, :team)")
                .param("coach", coach).param(TEAM_PARAM, pending).update();
        String auth = bearer(member, UserRole.ROLE_PLAYER, UserRole.ROLE_COACH);

        var result = mvc.perform(get(TEAMS).header(HttpHeaders.AUTHORIZATION, auth));

        assertThat(result.andReturn().getResponse().getContentType()).isEqualTo(MediaType.APPLICATION_JSON_VALUE);
        result.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(shared))
                .andExpect(jsonPath("$[0].logoLink").value(logo))
                .andExpect(jsonPath("$[0].roles").value(contains("ROLE_PLAYER", "ROLE_COACH")))
                .andExpect(jsonPath("$[1].id").value(coached))
                .andExpect(jsonPath("$[1].roles").value(contains("ROLE_COACH")))
                .andExpect(jsonPath("$[2].id").value(playing))
                .andExpect(jsonPath("$[2].roles").value(contains("ROLE_PLAYER")));
    }

    @Test
    void combines_tournament_links_before_pagination_even_without_a_published_schedule() throws Exception {
        final long member = fixture.organizer("my-tournaments-member");
        final long otherOwner = fixture.organizer("my-tournaments-other-owner");
        final long player = createPlayer(member);
        final long coachedTeam = fixture.team("Команда тренера");
        confirm(createCoach(member), coachedTeam);
        final long rosterTeam = fixture.team("Заявленная команда");
        final long currentTeam = fixture.team("Только текущий состав");
        final long opponent = fixture.team("Соперник");
        addToRoster(currentTeam, player);

        final long owned = fixture.tournament(member, List.of());
        final long coached = fixture.tournament(otherOwner, List.of(coachedTeam));
        final long rostered = fixture.tournament(otherOwner, List.of(rosterTeam));
        final long judged = fixture.tournament(otherOwner, List.of(currentTeam, opponent));
        fixture.tournament(otherOwner, List.of(currentTeam));
        confirmTournamentPlayer(coached, coachedTeam, player);
        confirmTournamentPlayer(rostered, rosterTeam, player);
        long stadium = fixture.attachStadium(otherOwner, judged, "Арена кабинета");
        long match = fixture.publishMatch(judged, stadium, currentTeam, opponent, OffsetDateTime.now().plusDays(1));
        jdbc.sql("UPDATE matches SET referee_id = :referee WHERE match_id = :match")
                .param("referee", fixture.refereeProfile(member)).param("match", match).update();
        String auth = bearer(member, UserRole.ROLE_PLAYER, UserRole.ROLE_COACH,
                UserRole.ROLE_ORGANIZER, UserRole.ROLE_REFEREE);

        var first = mvc.perform(get(TOURNAMENTS).header(HttpHeaders.AUTHORIZATION, auth).param("size", "2"));
        var second = mvc.perform(get(TOURNAMENTS).header(HttpHeaders.AUTHORIZATION, auth)
                .param("size", "2").param("page", "1"));

        assertThat(first.andReturn().getResponse().getContentType()).isEqualTo(MediaType.APPLICATION_JSON_VALUE);
        first.andExpect(status().isOk()).andExpect(jsonPath(TOTAL_ELEMENTS).value(4))
                .andExpect(jsonPath("$.items[0].id").value(judged))
                .andExpect(jsonPath("$.items[1].id").value(rostered));
        second.andExpect(status().isOk()).andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[0].id").value(coached))
                .andExpect(jsonPath("$.items[1].id").value(owned));
    }

    @Test
    void personal_lists_require_jwt_and_return_empty_results_for_users_without_links() throws Exception {
        String auth = bearer(fixture.user("my-lists-unaffiliated"), UserRole.ROLE_USER);

        mvc.perform(get(TEAMS)).andExpect(status().isUnauthorized());
        mvc.perform(get(TOURNAMENTS)).andExpect(status().isUnauthorized());
        var noTeams = mvc.perform(get(TEAMS).header(HttpHeaders.AUTHORIZATION, auth));
        mvc.perform(get(TOURNAMENTS).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath(TOTAL_ELEMENTS).value(0));
        mvc.perform(get(TOURNAMENTS).header(HttpHeaders.AUTHORIZATION, auth).param("page", "2147483647"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(TOURNAMENTS).header(HttpHeaders.AUTHORIZATION, auth).param("size", "101"))
                .andExpect(status().isBadRequest());

        var teamResponse = noTeams.andExpect(status().isOk()).andReturn().getResponse();
        assertThat(teamResponse.getContentAsString()).isEqualTo("[]");
    }

    private long createPlayer(long userId) {
        return jdbc.sql("INSERT INTO players (user_id) VALUES (:id) RETURNING player_id")
                .param("id", userId).query(Long.class).single();
    }

    private long createCoach(long userId) {
        return jdbc.sql(
                """
                INSERT INTO coaches (user_id, coach_qualification_level) VALUES (:id, 'C') RETURNING coach_id
                """).param("id", userId).query(Long.class).single();
    }

    private void confirm(long coach, long team) {
        jdbc.sql("INSERT INTO teams_coaches (coach_id, team_id) VALUES (:coach, :team)")
                .param("coach", coach).param(TEAM_PARAM, team).update();
    }

    private void addToRoster(long team, long player) {
        jdbc.sql("INSERT INTO teams_players (team_id, player_id) VALUES (:team, :player)")
                .param(TEAM_PARAM, team).param("player", player).update();
    }

    private void confirmTournamentPlayer(long tournament, long team, long player) {
        jdbc.sql(
                """
                INSERT INTO tournament_team_roster_players (tournament_id, team_id, player_id)
                VALUES (:tournament, :team, :player)
                """).param("tournament", tournament).param(TEAM_PARAM, team).param("player", player).update();
    }

    private String bearer(long id, UserRole... roles) {
        return "Bearer " + issuer.issue(new UserLoginResult(id, "personal-lists-test", Set.of(roles)));
    }
}
