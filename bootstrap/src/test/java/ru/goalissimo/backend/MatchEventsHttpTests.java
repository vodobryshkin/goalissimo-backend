package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.http.HttpMethod;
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
class MatchEventsHttpTests {

    private static final String EVENTS_PATH = "/api/v1/matches/{matchId}/events";
    private static final String EVENT_PATH = EVENTS_PATH + "/{eventId}";
    private static final String PLAYER_PATH = "$.playerId";
    private static final String MATCH_PARAMETER = "match";
    private static final String JSON = "application/json";
    private static final HttpMethod POST = HttpMethod.POST;
    private static final HttpMethod PATCH = HttpMethod.PATCH;
    private static final HttpMethod DELETE = HttpMethod.DELETE;
    private static final String DETAIL = "$.detail";
    private static final String GOAL = "{\"type\":\"GOAL\",\"description\":\"Гол\"}";
    private static final String GOAL_PLAYER_REQUIRED = "GOAL_PLAYER_REQUIRED";
    private static final String CHANGE = "{\"description\":\"Исправленное описание\"}";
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
                .andExpect(jsonPath("$[1].playerId").hasJsonPath())
                .andExpect(jsonPath("$[1].playerId").doesNotExist())
                .andReturn().getResponse();
        mvc.perform(get(EVENT_PATH, matches.first(), goal).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(goal))
                .andExpect(jsonPath(PLAYER_PATH).value(player))
                .andExpect(jsonPath("$.type").value("GOAL"));

        assertThat(list.getContentType()).isEqualTo(JSON);
    }

    @Test
    void rejects_nonpositive_match_ids_when_listing_events() throws Exception {
        long user = fixtures.user("events-viewer-" + UUID.randomUUID());
        String auth = bearer(user, UserRole.ROLE_USER);

        int zero = mvc.perform(get(EVENTS_PATH, 0).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();
        int negative = mvc.perform(get(EVENTS_PATH, -1).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();

        assertThat(List.of(zero, negative)).containsExactly(400, 400);
    }

    @Test
    void rejects_nonpositive_match_ids_when_reading_an_event() throws Exception {
        var matches = matches(false);
        long eventId = event(matches.first(), null);
        String auth = bearer(matches.owner(), UserRole.ROLE_USER);

        int zero = mvc.perform(get(EVENT_PATH, 0, eventId).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();
        int negative = mvc.perform(get(EVENT_PATH, -1, eventId).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();

        assertThat(List.of(zero, negative)).containsExactly(400, 400);
    }

    @Test
    void rejects_nonpositive_event_ids_when_reading_an_event() throws Exception {
        var matches = matches(false);
        String auth = bearer(matches.owner(), UserRole.ROLE_USER);

        int zero = mvc.perform(get(EVENT_PATH, matches.first(), 0).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();
        int negative = mvc.perform(get(EVENT_PATH, matches.first(), -1).header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getStatus();

        assertThat(List.of(zero, negative)).containsExactly(400, 400);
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
        mvc.perform(get(EVENT_PATH, UNKNOWN_ID, goal).header(HttpHeaders.AUTHORIZATION, auth))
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

    @Test
    void organizer_creates_and_assigned_referee_can_patch_and_delete() throws Exception {
        // Arrange
        var matches = matches(false);
        long player = playerInRoster(matches.first());
        long previous = fixtures.user("previous-event-referee");
        int previousProfile = fixtures.eligibleReferee(previous);
        long referee = fixtures.user("replacement-event-referee");
        int profile = fixtures.eligibleReferee(referee);
        String ownerAuth = bearer(matches.owner(), UserRole.ROLE_ORGANIZER);
        String refereeAuth = bearer(referee, UserRole.ROLE_REFEREE);
        String payload = "{\"type\":\"GOAL\",\"description\":\"Гол\",\"playerId\":%d}".formatted(player);

        // Act
        mvc.perform(MatchRefereeRequests.assign(matches.first(), previousProfile)
                        .header(HttpHeaders.AUTHORIZATION, ownerAuth))
                .andExpect(status().isNoContent());
        mvc.perform(MatchRefereeRequests.assign(matches.first(), profile)
                        .header(HttpHeaders.AUTHORIZATION, ownerAuth))
                .andExpect(status().isNoContent());
        mvc.perform(write(POST, EVENTS_PATH, ownerAuth, matches.first()).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath(PLAYER_PATH).value(player));

        long event = eventIdForMatch(matches.first());
        mvc.perform(write(PATCH, EVENT_PATH, bearer(previous, UserRole.ROLE_REFEREE), matches.first(), event)
                        .content(CHANGE))
                .andExpect(status().isForbidden());

        String changed = mvc.perform(write(PATCH, EVENT_PATH, refereeAuth, matches.first(), event).content(CHANGE))
                .andExpect(status().isOk())
                .andExpect(jsonPath(PLAYER_PATH).value(player))
                .andExpect(jsonPath("$.type").value("GOAL"))
                .andExpect(jsonPath("$.description").value("Исправленное описание"))
                .andReturn().getResponse().getContentAsString();

        mvc.perform(write(PATCH, EVENT_PATH, refereeAuth, matches.first(), event)
                        .content("{\"playerId\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(DETAIL).value(GOAL_PLAYER_REQUIRED));

        String persisted = mvc.perform(get(EVENT_PATH, matches.first(), event)
                        .header(HttpHeaders.AUTHORIZATION, ownerAuth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        mvc.perform(write(DELETE, EVENT_PATH, refereeAuth, matches.first(), event))
                .andExpect(status().isNoContent());
        mvc.perform(get(EVENT_PATH, matches.first(), event).header(HttpHeaders.AUTHORIZATION, ownerAuth))
                .andExpect(status().isNotFound());

        // Assert
        assertThat(persisted).isEqualTo(changed);
    }

    @Test
    void rejects_a_new_goal_without_a_player() throws Exception {
        var matches = matches(false);
        String auth = bearer(matches.owner(), UserRole.ROLE_ORGANIZER);
        String explicitNull = "{\"type\":\"GOAL\",\"description\":\"Гол\",\"playerId\":null}";

        mvc.perform(write(POST, EVENTS_PATH, auth, matches.first()).content(GOAL))
                .andExpect(status().isBadRequest()).andExpect(jsonPath(DETAIL).value(GOAL_PLAYER_REQUIRED));
        mvc.perform(write(POST, EVENTS_PATH, auth, matches.first()).content(explicitNull))
                .andExpect(status().isBadRequest()).andExpect(jsonPath(DETAIL).value(GOAL_PLAYER_REQUIRED));
        String persisted = mvc.perform(get(EVENTS_PATH, matches.first()).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(persisted).isEqualTo("[]");
    }

    @Test
    void rejects_changing_an_event_without_a_player_to_a_goal() throws Exception {
        var matches = matches(false);
        String auth = bearer(matches.owner(), UserRole.ROLE_ORGANIZER);
        String original = mvc.perform(write(POST, EVENTS_PATH, auth, matches.first())
                        .content("{\"type\":\"YELLOW_CARD\",\"description\":\"Предупреждение\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long event = eventIdForMatch(matches.first());

        mvc.perform(write(PATCH, EVENT_PATH, auth, matches.first(), event)
                        .content("{\"type\":\"GOAL\",\"description\":\"Исправление\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath(DETAIL).value(GOAL_PLAYER_REQUIRED));
        String persisted = mvc.perform(get(EVENT_PATH, matches.first(), event).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(persisted).isEqualTo(original);
    }

    @Test
    void rejects_writes_without_ownership_or_referee_assignment() throws Exception {
        var matches = matches(false);
        long event = event(matches.first(), null);
        long outsider = fixtures.organizer("other-" + UUID.randomUUID());
        String organizerAuth = bearer(outsider, UserRole.ROLE_ORGANIZER);
        String refereeAuth = bearer(referee("unassigned"), UserRole.ROLE_REFEREE);
        String ownerAsUser = bearer(matches.owner(), UserRole.ROLE_USER);

        mvc.perform(request(POST, EVENTS_PATH, matches.first()).contentType(JSON).content(GOAL))
                .andExpect(status().isUnauthorized());
        int createStatus = mvc.perform(write(POST, EVENTS_PATH, ownerAsUser, matches.first()).content(GOAL))
                .andReturn().getResponse().getStatus();
        int patchStatus = mvc.perform(write(PATCH, EVENT_PATH, organizerAuth, matches.first(), event)
                        .content(CHANGE)).andReturn().getResponse().getStatus();
        int deleteStatus = mvc.perform(write(DELETE, EVENT_PATH, refereeAuth, matches.first(), event))
                .andReturn().getResponse().getStatus();

        assertThat(List.of(createStatus, patchStatus, deleteStatus)).containsOnly(403);
    }

    @Test
    void rejects_writes_before_kickoff_and_to_another_match_event() throws Exception {
        var matches = matches(true);
        long event = event(matches.second(), null);
        String auth = bearer(matches.owner(), UserRole.ROLE_ORGANIZER);

        int createStatus = mvc.perform(write(POST, EVENTS_PATH, auth, matches.second()).content(GOAL))
                .andExpect(jsonPath(DETAIL).value("MATCH_NOT_STARTED")).andReturn().getResponse().getStatus();
        int patchStatus = mvc.perform(write(PATCH, EVENT_PATH, auth, matches.second(), event).content(CHANGE))
                .andReturn().getResponse().getStatus();
        int deleteStatus = mvc.perform(write(DELETE, EVENT_PATH, auth, matches.second(), event))
                .andReturn().getResponse().getStatus();
        mvc.perform(write(PATCH, EVENT_PATH, auth, matches.first(), event).content(CHANGE))
                .andExpect(status().isNotFound());
        mvc.perform(write(DELETE, EVENT_PATH, auth, matches.first(), event)).andExpect(status().isNotFound());

        assertThat(List.of(createStatus, patchStatus, deleteStatus)).containsOnly(409);
    }

    @Test
    void rejects_an_unregistered_player_and_invalid_event_bodies() throws Exception {
        var matches = matches(false);
        long outsider = player(fixtures.user("off-roster-" + UUID.randomUUID()));
        long event = event(matches.first(), null);
        String auth = bearer(matches.owner(), UserRole.ROLE_ORGANIZER);
        String payload = "{\"type\":\"GOAL\",\"description\":\"Гол\",\"playerId\":%d}".formatted(outsider);

        var response = mvc.perform(write(POST, EVENTS_PATH, auth, matches.first()).content(payload))
                .andExpect(jsonPath(DETAIL).value("PLAYER_NOT_IN_MATCH_ROSTER")).andReturn().getResponse();
        mvc.perform(write(POST, EVENTS_PATH, auth, matches.first()).content("{\"description\":\"Гол\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(write(PATCH, EVENT_PATH, auth, matches.first(), event).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(write(PATCH, EVENT_PATH, auth, matches.first(), event).content("{\"type\":null}"))
                .andExpect(status().isBadRequest());

        assertThat(response.getStatus()).isEqualTo(400);
    }

    private static MockHttpServletRequestBuilder write(
            HttpMethod method, String path, String auth, Object... ids
    ) {
        return request(method, path, ids).contentType(JSON).header(HttpHeaders.AUTHORIZATION, auth);
    }

    private long eventIdForMatch(long matchId) {
        return jdbc.sql("SELECT match_event_id FROM match_events WHERE match_id = :match")
                .param(MATCH_PARAMETER, matchId).query(Long.class).single();
    }

    private long referee(String name) {
        long user = fixtures.user(name + "-" + UUID.randomUUID());
        fixtures.eligibleReferee(user);
        return user;
    }

    private long playerInRoster(long match) {
        long player = player(fixtures.user("roster-" + UUID.randomUUID()));
        jdbc.sql(
                """
                INSERT INTO tournament_team_roster_players (tournament_id, team_id, player_id)
                SELECT tournament_id, first_team_id, :player FROM matches WHERE match_id = :match
                """).param("player", player).param(MATCH_PARAMETER, match).update();
        return player;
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
                """).param(MATCH_PARAMETER, match).param("player", player).query(Long.class).single();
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
