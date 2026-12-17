package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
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
class MatchEventsHttpTests {

    private static final String EVENTS_PATH = "/api/v1/matches/{matchId}/events";
    private static final String EVENT_PATH = EVENTS_PATH + "/{eventId}";
    private static final String PLAYER_PATH = "$.playerId";
    private static final long UNKNOWN_ID = Long.MAX_VALUE;

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final TournamentScheduleFixture fixtures;

    @Autowired
    MatchEventsHttpTests(
            MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer,
            TournamentDrawInPort draws, TournamentStadiumsInPort stadiums
    ) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
    }

    @Test
    void returns_ordered_events_and_reads_a_single_event() throws Exception {
        var matches = matches(true);
        long player = player(matches.owner());
        long goal = event(matches.first(), player);
        long next = event(matches.first(), null);
        event(matches.second(), null);
        String auth = bearer(matches.owner(), UserRole.ROLE_USER);

        var list = mvc.perform(get(EVENTS_PATH, matches.first()).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(goal))
                .andExpect(jsonPath("$[1].id").value(next))
                .andExpect(jsonPath("$[0].playerId").value(player))
                .andExpect(jsonPath("$[1].playerId").value(nullValue()))
                .andReturn().getResponse();
        mvc.perform(get(EVENT_PATH, matches.first(), goal).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(goal))
                .andExpect(jsonPath(PLAYER_PATH).value(player))
                .andExpect(jsonPath("$.type").value("GOAL"));

        assertThat(list.getContentType()).isEqualTo("application/json");
    }

    @Test
    void distinguishes_empty_matches_from_missing_matches_and_events() throws Exception {
        var matches = matches(false);
        long goal = event(matches.first(), null);
        String auth = bearer(matches.owner(), UserRole.ROLE_USER);

        var empty = mvc.perform(get(EVENTS_PATH, matches.second()).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk()).andExpect(content().json("[]")).andReturn().getResponse();
        mvc.perform(get(EVENTS_PATH, UNKNOWN_ID).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isNotFound());
        mvc.perform(get(EVENT_PATH, matches.second(), goal).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isNotFound());
        mvc.perform(get(EVENT_PATH, matches.first(), UNKNOWN_ID).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isNotFound());

        assertThat(empty.getContentAsString()).isEqualTo("[]");
    }

    @Test
    void rejects_unauthenticated_reads() throws Exception {
        int list = mvc.perform(get(EVENTS_PATH, UNKNOWN_ID)).andReturn().getResponse().getStatus();
        int event = mvc.perform(get(EVENT_PATH, UNKNOWN_ID, UNKNOWN_ID)).andReturn().getResponse().getStatus();

        assertThat(List.of(list, event)).containsOnly(401);
    }

    private EventMatches matches(boolean secondUpcoming) {
        String suffix = UUID.randomUUID().toString();
        long owner = fixtures.organizer("events-" + suffix);
        long firstTeam = fixtures.team("First");
        long secondTeam = fixtures.team("Second");
        long tournament = fixtures.tournament(owner, List.of(firstTeam, secondTeam));
        long stadium = fixtures.attachStadium(owner, tournament, "Arena " + suffix);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        long first = publish(tournament, stadium, firstTeam, secondTeam, now.minusHours(2));
        long second = publish(tournament, stadium, secondTeam, firstTeam,
                secondUpcoming ? now.plusDays(2) : now.minusHours(4));
        return new EventMatches(owner, first, second);
    }

    private long publish(long tournament, long stadium, long home, long away, OffsetDateTime start) {
        return jdbc.sql(
                """
                INSERT INTO matches (tournament_id, stadium_id, first_team_id, second_team_id, start_time, end_time)
                VALUES (:tournament, :stadium, :home, :away, :start, :end)
                RETURNING match_id
                """).param("tournament", tournament).param("stadium", stadium)
                .param("home", home).param("away", away).param("start", start)
                .param("end", start.plusHours(1)).query(Long.class).single();
    }

    private long event(long match, Long player) {
        return jdbc.sql(
                """
                INSERT INTO match_events (match_id, player_id, type, description)
                VALUES (:match, :player, 'GOAL', 'Событие матча') RETURNING match_event_id
                """).param("match", match).param("player", player, Types.BIGINT).query(Long.class).single();
    }

    private long player(long user) {
        return jdbc.sql("INSERT INTO players (user_id) VALUES (:user) RETURNING player_id")
                .param("user", user).query(Long.class).single();
    }

    private String bearer(long user, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(user, "events-viewer", Set.of(role)));
    }

    private record EventMatches(long owner, long first, long second) {
    }
}
