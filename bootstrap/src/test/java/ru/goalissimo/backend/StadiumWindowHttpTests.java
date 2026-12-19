package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class StadiumWindowHttpTests {

    private static final String STADIUMS = "/api/v1/tournaments/{tournamentId}/stadiums";
    private static final String WINDOW_PATH = STADIUMS + "/{stadiumId}/windows/{originalStart}/{originalEnd}";
    private static final String START = "2030-05-01T12:00:00+03:00";
    private static final String END = "2030-05-01T10:00:00Z";
    private static final String LATER = "2030-05-01T11:00:00Z";
    private static final String DETAIL = "$.detail";
    private static final StadiumWindow HOUR = window(START, END);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final TournamentScheduleFixture fixtures;
    private final JwtAccessTokenIssuer issuer;
    private final TournamentStadiumsInPort stadiums;

    @Autowired
    StadiumWindowHttpTests(MockMvc mvc, JdbcClient jdbc, TournamentDrawInPort draws,
            TournamentStadiumsInPort stadiums, JwtAccessTokenIssuer issuer) {
        this.mvc = mvc;
        this.stadiums = stadiums;
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
        this.issuer = issuer;
    }

    @Test
    void rejects_foreign_and_invalid_edits_then_moves_and_deletes_the_original_window() throws Exception {
        // Arrange
        long owner = fixtures.organizer("http-window-owner");
        long tournament = fixtures.tournament(owner, List.of());
        long stadium = fixtures.attachStadium(owner, tournament, "Поле для переноса", HOUR);
        var auth = bearer(owner);
        var foreign = bearer(fixtures.organizer("http-window-foreign"));

        // Act
        var denied = mvc.perform(delete(WINDOW_PATH, tournament, stadium, START, END)
                .header(HttpHeaders.AUTHORIZATION, foreign));
        var invalid = mvc.perform(put(WINDOW_PATH, tournament, stadium, START, END).header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(body(LATER, END)));
        var moved = mvc.perform(put(WINDOW_PATH, tournament, stadium, START, END).header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(body(END, LATER)));
        final var stale = mvc.perform(delete(WINDOW_PATH, tournament, stadium, START, END)
                .header(HttpHeaders.AUTHORIZATION, auth));
        final var saved = mvc.perform(get(STADIUMS, tournament).header(HttpHeaders.AUTHORIZATION, auth));
        final var deleted = mvc.perform(delete(WINDOW_PATH, tournament, stadium, END, LATER)
                .header(HttpHeaders.AUTHORIZATION, auth));

        // Assert
        denied.andExpect(status().isForbidden());
        invalid.andExpect(status().isBadRequest()).andExpect(jsonPath(DETAIL).value("INVALID_STADIUM_WINDOW"));
        moved.andExpect(status().isOk()).andExpect(jsonPath("$.windows.length()").value(1));
        stale.andExpect(status().isNotFound()).andExpect(jsonPath(DETAIL).value("STADIUM_WINDOW_NOT_FOUND"));
        saved.andExpect(jsonPath("$[0].windows[0].start").value(END)).andExpect(jsonPath("$[0].windows[0].end").value(LATER));
        deleted.andExpect(status().isOk()).andExpect(jsonPath("$.windows").isEmpty());
        assertThat(stadiums.list(owner, tournament).getFirst().getWindows()).isEmpty();
    }

    @Test
    void keeps_an_alternate_window_and_identifies_the_match_when_its_last_window_would_be_lost() throws Exception {
        // Arrange
        long owner = fixtures.organizer("http-window-match");
        long first = fixtures.team("Динамо");
        long second = fixtures.team("Спартак");
        long tournament = fixtures.tournament(owner, List.of(first, second));
        long stadium = fixtures.attachStadium(owner, tournament, "Поле для матча", HOUR, window(START, LATER));
        long match = fixtures.publishMatch(tournament, stadium, first, second, OffsetDateTime.parse(END));
        var auth = bearer(owner);

        // Act
        var retained = mvc.perform(delete(WINDOW_PATH, tournament, stadium, START, LATER)
                .header(HttpHeaders.AUTHORIZATION, auth));
        var edit = mvc.perform(put(WINDOW_PATH, tournament, stadium, START, END).header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(body(END, LATER)));
        var removal = mvc.perform(delete(WINDOW_PATH, tournament, stadium, START, END).header(HttpHeaders.AUTHORIZATION, auth));
        final var saved = mvc.perform(get(STADIUMS, tournament).header(HttpHeaders.AUTHORIZATION, auth));

        // Assert
        retained.andExpect(status().isOk()).andExpect(jsonPath("$.windows.length()").value(1));
        for (var conflict : List.of(edit, removal)) {
            conflict.andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("PUBLISHED_MATCH_OUTSIDE_WINDOW"))
                    .andExpect(jsonPath("$.matchId").value(match));
        }
        saved.andExpect(jsonPath("$[0].windows.length()").value(1))
                .andExpect(jsonPath("$[0].windows[0].start").value(HOUR.getStart().toString()))
                .andExpect(jsonPath("$[0].windows[0].end").value(END));
        assertThat(stadiums.list(owner, tournament).getFirst().getWindows()).usingRecursiveComparison().isEqualTo(List.of(HOUR));
    }

    private String bearer(long userId) {
        return "Bearer " + issuer.issue(new UserLoginResult(userId, "venue-http", Set.of(UserRole.ROLE_ORGANIZER)));
    }

    private static StadiumWindow window(String start, String end) {
        return new StadiumWindow(OffsetDateTime.parse(start).toInstant(), OffsetDateTime.parse(end).toInstant());
    }

    private static String body(String start, String end) {
        return
                """
                {"start":"%s","end":"%s"}
                """.formatted(start, end);
    }
}
