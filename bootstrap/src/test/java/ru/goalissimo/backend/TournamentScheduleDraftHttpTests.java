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
class TournamentScheduleDraftHttpTests {

    private static final String SCHEDULE = "/api/v1/tournaments/{tournamentId}/schedule";
    private static final String DRAFTS = SCHEDULE + "/drafts";
    private static final String MATCH = DRAFTS + "/{draftId}/matches/{matchId}";
    private static final String PUBLICATION = DRAFTS + "/{draftId}/publication";
    private static final String DURATION = "{\"durationMinutes\":60}";
    private static final String DETAIL = "$.detail";
    private static final Instant START = Instant.parse("2030-09-10T08:00:00Z");
    private static final Instant MID = START.plusSeconds(3600);
    private static final Instant END = MID.plusSeconds(3600);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final ObjectMapper json;
    private final TournamentScheduleFixture fixtures;

    @Autowired
    TournamentScheduleDraftHttpTests(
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
    void a_coach_sees_the_previous_publication_until_the_owner_confirms_the_moved_match() throws Exception {
        // Arrange
        long owner = fixtures.organizer("schedule-draft-http-owner");
        long team = fixtures.team("Север");
        long tournament = fixtures.tournament(owner, List.of(team, fixtures.team("Юг")));
        fixtures.confirmDraw(owner, tournament);
        fixtures.attachStadium(owner, tournament, "Основная арена", new StadiumWindow(START, MID));
        long other = fixtures.attachStadium(owner, tournament, "Другая арена", new StadiumWindow(START, END));
        String organizer = bearer(owner, UserRole.ROLE_ORGANIZER);
        String coach = bearer(coach(team), UserRole.ROLE_COACH);
        String before = mvc.perform(generate(SCHEDULE, tournament, organizer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var generated = mvc.perform(generate(DRAFTS, tournament, organizer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var draft = json.readTree(generated);
        long draftId = draft.path("id").asLong();
        long matchId = draft.path("matches").get(0).path("id").asLong();

        // Act
        var moved = mvc.perform(move(tournament, draftId, matchId, organizer, other, "2030-09-10T12:00:00+03:00"));
        var previous = mvc.perform(read(SCHEDULE, tournament, coach));
        var secret = mvc.perform(read(DRAFTS, tournament, coach));
        final var publication = mvc.perform(MockMvcRequestBuilders.put(PUBLICATION, tournament, draftId)
                .header(HttpHeaders.AUTHORIZATION, organizer));
        final var latest = mvc.perform(read(SCHEDULE, tournament, coach));

        // Assert
        moved.andExpect(status().isOk()).andExpect(jsonPath("$.matches[0].start").value(MID.toString()));
        previous.andExpect(status().isOk()).andExpect(content().json(before));
        secret.andExpect(status().isForbidden());
        publication.andExpect(status().isOk()).andExpect(jsonPath("$[0].stadium.id").value(other))
                .andExpect(jsonPath("$[0].end").value(END.toString()));
        assertThat(latest.andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .isEqualTo(publication.andReturn().getResponse().getContentAsString());
    }

    @Test
    void rejects_an_offsetless_time_and_a_move_outside_the_window_without_editing_the_draft() throws Exception {
        // Arrange
        long owner = fixtures.organizer("schedule-draft-http-window");
        long tournament = fixtures.tournament(owner, List.of(fixtures.team("Первый"), fixtures.team("Второй")));
        fixtures.confirmDraw(owner, tournament);
        long stadium = fixtures.attachStadium(owner, tournament, "Площадка на час", new StadiumWindow(START, MID));
        String organizer = bearer(owner, UserRole.ROLE_ORGANIZER);
        String generated = mvc.perform(generate(DRAFTS, tournament, organizer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var draft = json.readTree(generated);
        long draftId = draft.path("id").asLong();
        long matchId = draft.path("matches").get(0).path("id").asLong();

        // Act
        var badStart = mvc.perform(move(tournament, draftId, matchId, organizer, stadium, "2030-09-10T09:00:00"));
        var outside = mvc.perform(move(tournament, draftId, matchId, organizer, stadium, MID.toString()));
        var current = mvc.perform(read(DRAFTS, tournament, organizer));

        // Assert
        badStart.andExpect(status().isBadRequest()).andExpect(jsonPath(DETAIL).value("INVALID_SCHEDULE_REQUEST"));
        outside.andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("SCHEDULE_OUTSIDE_STADIUM_WINDOW"));
        assertThat(current.andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .isEqualTo(generated);
    }

    private long coach(long teamId) {
        long user = fixtures.user("schedule-draft-http-coach");
        jdbc.sql(
                """
                WITH added AS (
                    INSERT INTO coaches (user_id, coach_qualification_level) VALUES (:id, 'C') RETURNING coach_id
                )
                INSERT INTO teams_coaches (team_id, coach_id) SELECT :team, coach_id FROM added
                """).param("id", user).param("team", teamId).update();
        return user;
    }

    private String bearer(long userId, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(userId, "schedule-draft-http", Set.of(role)));
    }

    private static MockHttpServletRequestBuilder generate(String path, long tournament, String auth) {
        return MockMvcRequestBuilders.post(path, tournament).header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(DURATION);
    }

    private static MockHttpServletRequestBuilder read(String path, long tournament, String auth) {
        return MockMvcRequestBuilders.get(path, tournament).header(HttpHeaders.AUTHORIZATION, auth);
    }

    private static MockHttpServletRequestBuilder move(
            long tournament, long draftId, long matchId, String auth, long stadium, String start
    ) {
        return MockMvcRequestBuilders.put(MATCH, tournament, draftId, matchId)
                .header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"stadiumId\":%d,\"start\":\"%s\"}".formatted(stadium, start));
    }
}
