package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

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

@Testcontainers
@SpringBootTest(properties = "spring.jpa.open-in-view=false")
@AutoConfigureMockMvc
class TeamStatisticsHttpTests {

    private static final String PATH = "/api/v1/statistics/teams/{teamId}";
    private static final String PLAYED = "$.played";
    private static final String WINS = "$.wins";
    private static final String WIN_PERCENT = "$.winPercent";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final TournamentScheduleFixture fixtures;

    @Autowired
    TeamStatisticsHttpTests(
            MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer,
            TournamentDrawInPort draws, TournamentStadiumsInPort stadiums
    ) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
    }

    @Test
    void counts_confirmed_finished_matches_and_wins_on_either_side() throws Exception {
        long owner = fixtures.organizer("team-statistics-owner");
        final long team = fixtures.team("Статистика");
        long opponent = fixtures.team("Соперник");
        long thirdTeam = fixtures.team("Другая команда");
        long tournament = fixtures.tournament(owner, List.of(team, opponent, thirdTeam));
        long stadium = fixtures.attachStadium(owner, tournament, "Арена");
        long otherTournament = fixtures.tournament(owner, List.of(team, opponent, thirdTeam));
        final long otherStadium = fixtures.attachStadium(owner, otherTournament, "Вторая арена");
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime finished = now.minusHours(2);

        confirm(fixtures.publishMatch(tournament, stadium, team, opponent, finished),
                2, 1, "FIRST_TEAM_WIN_REGULATION", now);
        confirm(fixtures.publishMatch(tournament, stadium, opponent, team, finished),
                0, 0, "SECOND_TEAM_WIN_PENALTIES", now);
        confirm(fixtures.publishMatch(tournament, stadium, thirdTeam, team, finished),
                3, 2, "FIRST_TEAM_WIN_EXTRA_TIME", now);
        confirm(fixtures.publishMatch(otherTournament, otherStadium, team, thirdTeam, finished),
                1, 1, "DRAW_REGULATION", now);
        confirm(fixtures.publishMatch(otherTournament, otherStadium, team, opponent, now.plusDays(1)),
                2, 1, "FIRST_TEAM_WIN_REGULATION", now);
        confirm(fixtures.publishMatch(otherTournament, otherStadium, opponent, team, finished),
                1, 0, null, now);
        confirm(fixtures.publishMatch(tournament, stadium, thirdTeam, opponent, finished),
                1, 0, "FIRST_TEAM_WIN_REGULATION", now);
        fixtures.publishMatch(otherTournament, otherStadium, thirdTeam, team, finished);

        var result = mvc.perform(get(PATH, team).header(HttpHeaders.AUTHORIZATION, bearer(owner)));

        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(200);
        result.andExpect(jsonPath("$.teamId").value(team))
                .andExpect(jsonPath(PLAYED).value(4))
                .andExpect(jsonPath(WINS).value(2))
                .andExpect(jsonPath(WIN_PERCENT).value(50.0));
    }

    @Test
    void returns_a_null_percentage_for_a_team_without_finished_matches() throws Exception {
        long team = fixtures.team("Без матчей");
        String auth = bearer(fixtures.user("team-statistics-reader"));

        var result = mvc.perform(get(PATH, team).header(HttpHeaders.AUTHORIZATION, auth));

        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(200);
        result.andExpect(jsonPath(PLAYED).value(0))
                .andExpect(jsonPath(WINS).value(0))
                .andExpect(jsonPath(WIN_PERCENT).value(nullValue()));
    }

    @Test
    void requires_a_token_and_rejects_unknown_or_invalid_team_ids() throws Exception {
        String auth = bearer(fixtures.user("team-statistics-unknown"));

        int guest = mvc.perform(get(PATH, Long.MAX_VALUE)).andReturn().getResponse().getStatus();
        int unknown = mvc.perform(get(PATH, Long.MAX_VALUE).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();
        int invalid = mvc.perform(get(PATH, 0).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();

        assertThat(List.of(guest, unknown, invalid)).containsExactly(401, 404, 400);
    }

    private void confirm(long matchId, int firstScore, int secondScore, String result, OffsetDateTime confirmedAt) {
        jdbc.sql(
                """
                UPDATE matches
                SET first_team_score = :first, second_team_score = :second,
                    result = :outcome, result_confirmed_at = :confirmedAt
                WHERE match_id = :match
                """).param("first", firstScore).param("second", secondScore).param("outcome", result)
                .param("confirmedAt", confirmedAt).param("match", matchId).update();
    }

    private String bearer(long userId) {
        return "Bearer " + issuer.issue(new UserLoginResult(userId, "team-statistics", Set.of(UserRole.ROLE_USER)));
    }
}
