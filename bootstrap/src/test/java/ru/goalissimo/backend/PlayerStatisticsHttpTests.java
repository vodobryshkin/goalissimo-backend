package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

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
import org.springframework.test.json.JsonCompareMode;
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
class PlayerStatisticsHttpTests {

    private static final String PATH = "/api/v1/statistics/players/{playerId}";
    private static final String GOAL = "GOAL";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final TournamentScheduleFixture fixtures;

    @Autowired
    PlayerStatisticsHttpTests(
            MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer,
            TournamentDrawInPort draws, TournamentStadiumsInPort stadiums
    ) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
    }

    @Test
    void counts_player_goals_only_in_finished_matches_with_confirmed_scores() throws Exception {
        long owner = fixtures.organizer("player-statistics-owner");
        long firstTeam = fixtures.team("Первая команда");
        long secondTeam = fixtures.team("Вторая команда");
        long thirdTeam = fixtures.team("Третья команда");
        long tournament = fixtures.tournament(owner, List.of(firstTeam, secondTeam, thirdTeam));
        long stadium = fixtures.attachStadium(owner, tournament, "Арена");
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime ended = now.minusHours(2);
        final long finished = fixtures.publishMatch(tournament, stadium, firstTeam, secondTeam, ended);
        final long unconfirmed = fixtures.publishMatch(tournament, stadium, secondTeam, thirdTeam, ended);
        long future = fixtures.publishMatch(tournament, stadium, firstTeam, thirdTeam, now.plusDays(1));
        confirm(finished, now);
        confirm(future, now);

        final long playerId = player("player-statistics-scorer");
        event(finished, playerId, GOAL);
        event(finished, playerId, GOAL);
        event(finished, playerId, "OWN_GOAL");
        event(finished, player("player-statistics-other"), GOAL);
        event(unconfirmed, playerId, GOAL);
        event(future, playerId, GOAL);

        var result = mvc.perform(get(PATH, playerId).header(HttpHeaders.AUTHORIZATION, bearer(owner)));

        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(200);
        result.andExpect(content().json(expectedStatistics(playerId, 2), JsonCompareMode.STRICT));
    }

    @Test
    void returns_zero_goals_for_an_existing_player_without_events() throws Exception {
        long playerId = player("player-statistics-without-goals");
        String auth = bearer(fixtures.user("player-statistics-reader"));

        var result = mvc.perform(get(PATH, playerId).header(HttpHeaders.AUTHORIZATION, auth));

        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(200);
        result.andExpect(content().json(expectedStatistics(playerId, 0), JsonCompareMode.STRICT));
    }

    @Test
    void requires_a_token_and_rejects_unknown_or_invalid_player_ids() throws Exception {
        String auth = bearer(fixtures.user("player-statistics-unknown"));

        int guest = mvc.perform(get(PATH, Long.MAX_VALUE)).andReturn().getResponse().getStatus();
        int unknown = mvc.perform(get(PATH, Long.MAX_VALUE).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();
        int invalid = mvc.perform(get(PATH, 0).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();

        assertThat(List.of(guest, unknown, invalid)).containsExactly(401, 404, 400);
    }

    private long player(String username) {
        return jdbc.sql("INSERT INTO players (user_id) VALUES (:user) RETURNING player_id")
                .param("user", fixtures.user(username)).query(Long.class).single();
    }

    private void confirm(long matchId, OffsetDateTime confirmedAt) {
        jdbc.sql(
                """
                UPDATE matches
                SET first_team_score = 3, second_team_score = 1, result_confirmed_at = :confirmedAt
                WHERE match_id = :match
                """).param("match", matchId).param("confirmedAt", confirmedAt).update();
    }

    private void event(long matchId, long playerId, String type) {
        jdbc.sql(
                """
                INSERT INTO match_events (match_id, player_id, type, description)
                VALUES (:match, :player, :type, 'Событие матча')
                """).param("match", matchId).param("player", playerId).param("type", type).update();
    }

    private String bearer(long userId) {
        return "Bearer " + issuer.issue(
                new UserLoginResult(userId, "player-statistics", Set.of(UserRole.ROLE_USER)));
    }

    private String expectedStatistics(long playerId, long goals) {
        return "{\"playerId\": %d, \"goals\": %d}".formatted(playerId, goals);
    }
}
