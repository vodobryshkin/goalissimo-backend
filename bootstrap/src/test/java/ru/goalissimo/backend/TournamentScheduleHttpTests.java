package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class TournamentScheduleHttpTests {

    private static final String PATH = "/api/v1/tournaments/{tournamentId}/schedule";
    private static final String DETAIL = "$.detail";
    private static final String STADIUM = "Стадион расписания";
    private static final Instant START = Instant.parse("2030-08-10T08:00:00Z");
    private static final Instant END = START.plusSeconds(3600);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final ObjectMapper json;
    private final TournamentScheduleFixture fixtures;

    @Autowired
    TournamentScheduleHttpTests(
            MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer, ObjectMapper json,
            TournamentDrawInPort draws, TournamentStadiumsInPort stadiums
    ) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.json = json;
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
    }

    @Test
    void organizer_generates_and_registered_coach_and_player_can_read_the_saved_match() throws Exception {
        // Arrange
        long owner = fixtures.organizer("schedule-http-owner");
        long north = fixtures.team("Север");
        long south = fixtures.team("Юг");
        long tournamentId = fixtures.tournament(owner, List.of(north, south));
        fixtures.confirmDraw(owner, tournamentId);
        long stadiumId = fixtures.attachStadium(owner, tournamentId, STADIUM, new StadiumWindow(START, END));
        String organizer = bearer(owner, UserRole.ROLE_ORGANIZER);
        String coach = bearer(coach("schedule-http-coach", north), UserRole.ROLE_COACH);
        String player = bearer(player("schedule-http-player", south), UserRole.ROLE_PLAYER);

        // Act
        var empty = mvc.perform(read(tournamentId, coach));
        var generated = mvc.perform(generate(tournamentId, organizer, 60));
        var coachView = mvc.perform(read(tournamentId, coach));
        var playerView = mvc.perform(read(tournamentId, player));

        // Assert
        empty.andExpect(status().isOk()).andExpect(content().json("[]"));
        var result = generated.andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stadium.id").value(stadiumId))
                .andExpect(jsonPath("$[0].stadium.title").value(STADIUM))
                .andExpect(jsonPath("$[0].stadium.city").value("Казань"))
                .andExpect(jsonPath("$[0].stadium.address").value("Полевая 5"))
                .andExpect(jsonPath("$[0].start").value(START.toString()))
                .andExpect(jsonPath("$[0].end").value(END.toString()))
                .andReturn().getResponse().getContentAsString();
        coachView.andExpect(status().isOk()).andExpect(content().json(result));
        playerView.andExpect(status().isOk()).andExpect(content().json(result));
        var match = json.readTree(result).get(0);
        assertThat(List.of(match.path("firstTeam").path("id").asLong(),
                match.path("secondTeam").path("id").asLong())).containsExactlyInAnyOrder(north, south);
    }

    @Test
    void rejects_anonymous_users_viewers_outside_the_tournament_and_generation_by_a_coach() throws Exception {
        // Arrange
        long owner = fixtures.organizer("schedule-http-secure");
        long outsider = fixtures.organizer("schedule-http-outsider");
        long team = fixtures.team("Участник");
        long tournamentId = fixtures.tournament(owner, List.of(team, fixtures.team("Соперник")));
        String organizer = bearer(outsider, UserRole.ROLE_ORGANIZER);
        String coach = bearer(coach("schedule-http-read-only", team), UserRole.ROLE_COACH);
        long outsiderCoachId = coach("schedule-http-coach-outsider", fixtures.team("Другая команда"));

        // Act
        var anonymous = mvc.perform(MockMvcRequestBuilders.get(PATH, tournamentId));
        var foreign = mvc.perform(generate(tournamentId, organizer, 60));
        var wrongRole = mvc.perform(generate(tournamentId, coach, 60));
        final var unrelated = mvc.perform(read(tournamentId, bearer(outsiderCoachId, UserRole.ROLE_COACH)));

        // Assert
        anonymous.andExpect(status().isUnauthorized());
        foreign.andExpect(status().isForbidden());
        wrongRole.andExpect(status().isForbidden());
        unrelated.andExpect(status().isForbidden()).andExpect(jsonPath(DETAIL).value("SCHEDULE_ACCESS_DENIED"));
        assertThat(mvc.perform(read(tournamentId, bearer(owner, UserRole.ROLE_ORGANIZER)))
                .andReturn().getResponse().getContentAsString()).isEqualTo("[]");
    }

    @Test
    void reports_invalid_duration_missing_draw_and_conflict_without_erasing_the_saved_match() throws Exception {
        // Arrange
        long owner = fixtures.organizer("schedule-http-conflict");
        long tournamentId = fixtures.tournament(owner, List.of(fixtures.team("Восток"), fixtures.team("Запад")));
        String auth = bearer(owner, UserRole.ROLE_ORGANIZER);
        var notReady = mvc.perform(generate(tournamentId, auth, 60));
        fixtures.confirmDraw(owner, tournamentId);
        fixtures.attachStadium(owner, tournamentId, "Маленькое поле", new StadiumWindow(START, END));
        var saved = mvc.perform(generate(tournamentId, auth, 60))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        // Act
        var badDuration = mvc.perform(generate(tournamentId, auth, 0));
        var conflict = mvc.perform(generate(tournamentId, auth, 61));
        var current = mvc.perform(read(tournamentId, auth));

        // Assert
        notReady.andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("SCHEDULE_DRAW_REQUIRED"));
        badDuration.andExpect(status().isBadRequest()).andExpect(jsonPath(DETAIL).value("INVALID_SCHEDULE_REQUEST"));
        conflict.andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("SCHEDULE_CONFLICT"));
        assertThat(current.andReturn().getResponse().getContentAsString()).isEqualTo(saved);
    }

    private long coach(String name, long teamId) {
        long userId = fixtures.user(name);
        jdbc.sql(
                """
                WITH coach AS (
                    INSERT INTO coaches (user_id, coach_qualification_level) VALUES (:id, 'C') RETURNING coach_id
                )
                INSERT INTO teams_coaches (team_id, coach_id) SELECT :team, coach_id FROM coach
                """).param("id", userId).param("team", teamId).update();
        return userId;
    }

    private long player(String name, long teamId) {
        long userId = fixtures.user(name);
        jdbc.sql(
                """
                WITH player AS (INSERT INTO players (user_id) VALUES (:id) RETURNING player_id)
                INSERT INTO teams_players (team_id, player_id) SELECT :team, player_id FROM player
                """).param("id", userId).param("team", teamId).update();
        return userId;
    }

    private String bearer(long userId, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(userId, "schedule-http", Set.of(role)));
    }

    private static MockHttpServletRequestBuilder generate(long tournamentId, String auth, int durationMinutes) {
        return MockMvcRequestBuilders.post(PATH, tournamentId).header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"durationMinutes\":" + durationMinutes + "}");
    }

    private static MockHttpServletRequestBuilder read(long tournamentId, String auth) {
        return MockMvcRequestBuilders.get(PATH, tournamentId).header(HttpHeaders.AUTHORIZATION, auth);
    }
}
