package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

@Testcontainers
@SpringBootTest(properties = "spring.jpa.open-in-view=false")
@AutoConfigureMockMvc
class MatchResultWriteHttpTests {

    private static final String PATH = "/api/v1/matches/{matchId}/result";
    private static final String DETAIL = "$.detail";
    private static final String MATCH_PARAMETER = "match";
    private static final String ZERO_SCORE = "{\"firstTeamScore\":0,\"secondTeamScore\":0}";
    private static final String AWAY_GOAL = "{\"firstTeamScore\":0,\"secondTeamScore\":1}";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final TournamentScheduleFixture fixtures;

    @Autowired
    MatchResultWriteHttpTests(
            MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer,
            TournamentDrawInPort draws, TournamentStadiumsInPort stadiums
    ) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
    }

    @Test
    void owner_confirms_a_draw_and_the_assigned_referee_corrects_it_after_an_own_goal() throws Exception {
        var match = publish("correction", now().minusHours(1));
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER, ZERO_SCORE))
                .andExpect(status().isNoContent());
        var originalScore = storedScore(match.id());

        long referee = referee("result-assigned");
        jdbc.sql(
                """
                UPDATE matches SET referee_id = (SELECT referee_id FROM referees WHERE user_id = :referee)
                WHERE match_id = :match
                """).param("referee", referee).param(MATCH_PARAMETER, match.id()).update();
        long player = jdbc.sql("INSERT INTO players (user_id) VALUES (:user) RETURNING player_id")
                .param("user", fixtures.user("result-scorer")).query(Long.class).single();
        jdbc.sql(
                """
                INSERT INTO tournament_team_roster_players (tournament_id, team_id, player_id)
                SELECT tournament_id, first_team_id, :player FROM matches WHERE match_id = :match
                """).param("player", player).param(MATCH_PARAMETER, match.id()).update();
        jdbc.sql(
                """
                INSERT INTO match_events (match_id, player_id, type, description)
                VALUES (:match, :player, 'OWN_GOAL', 'Own goal')
                """).param(MATCH_PARAMETER, match.id()).param("player", player).update();

        mvc.perform(write(match.id(), referee, UserRole.ROLE_REFEREE, AWAY_GOAL))
                .andExpect(status().isNoContent());
        mvc.perform(write(match.id(), referee, UserRole.ROLE_REFEREE, ZERO_SCORE))
                .andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("MATCH_RESULT_SCORE_MISMATCH"));

        assertThat(List.of(originalScore, storedScore(match.id())))
                .containsExactly(List.of(0, 0), List.of(0, 1));
    }

    @Test
    void rejects_anonymous_users_nonowners_and_unassigned_referees() throws Exception {
        var match = publish("permissions", now().minusHours(1));
        long outsider = fixtures.organizer("result-outsider");
        long referee = referee("result-unassigned");

        mvc.perform(put(PATH, match.id()).contentType(MediaType.APPLICATION_JSON).content(ZERO_SCORE))
                .andExpect(status().isUnauthorized());
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_USER, ZERO_SCORE))
                .andExpect(status().isForbidden());
        mvc.perform(write(match.id(), outsider, UserRole.ROLE_ORGANIZER, ZERO_SCORE))
                .andExpect(status().isForbidden());
        mvc.perform(write(match.id(), referee, UserRole.ROLE_REFEREE, ZERO_SCORE))
                .andExpect(status().isForbidden());

        assertThat(storedScore(match.id())).isEmpty();
    }

    @Test
    void rejects_an_unfinished_missing_or_invalid_match_result() throws Exception {
        var match = publish("unfinished", now().plusMinutes(20));
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER, ZERO_SCORE))
                .andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("MATCH_NOT_ENDED"));
        mvc.perform(write(Long.MAX_VALUE, match.owner(), UserRole.ROLE_ORGANIZER, ZERO_SCORE))
                .andExpect(status().isNotFound());
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER, "{\"firstTeamScore\":-1,\"secondTeamScore\":0}"))
                .andExpect(status().isBadRequest());

        assertThat(storedScore(match.id())).isEmpty();
    }

    @Test
    void refuses_to_confirm_a_result_when_a_goal_has_no_team() throws Exception {
        var match = publish("unresolved", now().minusHours(1));
        jdbc.sql("INSERT INTO match_events (match_id, type, description) VALUES (:match, 'GOAL', 'Unassigned goal')")
                .param(MATCH_PARAMETER, match.id()).update();

        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER, ZERO_SCORE))
                .andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("MATCH_GOAL_TEAM_UNRESOLVED"));

        assertThat(storedScore(match.id())).isEmpty();
    }

    private List<Integer> storedScore(long match) {
        return jdbc.sql(
                """
                SELECT first_team_score, second_team_score
                FROM matches WHERE match_id = :match AND result_confirmed_at IS NOT NULL
                """).param(MATCH_PARAMETER, match).query((row, index) -> List.of(row.getInt(1), row.getInt(2)))
                .optional().orElseGet(List::of);
    }

    private PublishedMatch publish(String name, OffsetDateTime end) {
        long owner = fixtures.organizer("result-" + name);
        long home = fixtures.team("Home");
        long away = fixtures.team("Away");
        long tournament = fixtures.tournament(owner, List.of(home, away));
        long stadium = fixtures.attachStadium(owner, tournament, "Arena");
        return new PublishedMatch(fixtures.publishMatch(tournament, stadium, home, away, end), owner);
    }

    private long referee(String name) {
        long user = fixtures.user(name);
        jdbc.sql("INSERT INTO referees (user_id, referee_qualification_level) VALUES (:user, 'A')")
                .param("user", user).update();
        return user;
    }

    private MockHttpServletRequestBuilder write(long match, long user, UserRole role, String score) {
        String jwt = issuer.issue(new UserLoginResult(user, "result-editor", Set.of(role)));
        return put(PATH, match).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON).content(score);
    }

    private static OffsetDateTime now() {
        return OffsetDateTime.now(ZoneOffset.UTC);
    }

    private record PublishedMatch(long id, long owner) {
    }
}
