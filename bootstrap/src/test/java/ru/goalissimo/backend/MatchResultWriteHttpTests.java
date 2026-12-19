package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
    private static final String CARD = "/api/v1/matches/{matchId}";
    private static final String REFEREE_ID = "$.refereeId";
    private static final String ZERO_SCORE =
            "{\"firstTeamScore\":0,\"secondTeamScore\":0,\"result\":\"DRAW_REGULATION\"}";
    private static final String AWAY_GOAL =
            "{\"firstTeamScore\":0,\"secondTeamScore\":1,\"result\":\"SECOND_TEAM_WIN_REGULATION\"}";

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
        // Arrange
        var match = publish("correction", now().minusHours(1));
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER, ZERO_SCORE))
                .andExpect(status().isNoContent());
        final var originalScore = storedScore(match.id());

        long referee = fixtures.user("result-correction-referee");
        int profile = fixtures.eligibleReferee(referee);
        mvc.perform(assign(match.id(), profile, bearer(match.owner(), UserRole.ROLE_ORGANIZER)))
                .andExpect(status().isNoContent());
        addOwnGoal(match.id());

        // Act
        mvc.perform(write(match.id(), referee, UserRole.ROLE_REFEREE, AWAY_GOAL))
                .andExpect(status().isNoContent());
        mvc.perform(write(match.id(), referee, UserRole.ROLE_REFEREE, ZERO_SCORE))
                .andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("MATCH_RESULT_SCORE_MISMATCH"));

        // Assert
        assertThat(List.of(originalScore, storedScore(match.id())))
                .containsExactly(List.of(0, 0), List.of(0, 1));
    }

    @Test
    void replacementInCardTransfersResultAccess() throws Exception {
        var match = publish("referee-change", now().minusHours(1));
        long previous = fixtures.user("previous-result-referee");
        int previousProfile = fixtures.eligibleReferee(previous);
        long referee = fixtures.user("result-assigned");
        int profile = fixtures.eligibleReferee(referee);
        String ownerAuth = bearer(match.owner(), UserRole.ROLE_ORGANIZER);

        mvc.perform(get(CARD, match.id()).header(HttpHeaders.AUTHORIZATION, ownerAuth))
                .andExpect(status().isOk()).andExpect(jsonPath(REFEREE_ID).hasJsonPath())
                .andExpect(jsonPath(REFEREE_ID).doesNotExist());
        mvc.perform(assign(match.id(), previousProfile, ownerAuth)).andExpect(status().isNoContent());
        mvc.perform(get(CARD, match.id()).header(HttpHeaders.AUTHORIZATION, ownerAuth))
                .andExpect(status().isOk()).andExpect(jsonPath(REFEREE_ID).value(previousProfile));
        mvc.perform(write(match.id(), previous, UserRole.ROLE_REFEREE, ZERO_SCORE)).andExpect(status().isNoContent());
        mvc.perform(assign(match.id(), profile, ownerAuth)).andExpect(status().isNoContent());
        mvc.perform(get(CARD, match.id()).header(HttpHeaders.AUTHORIZATION, ownerAuth))
                .andExpect(status().isOk()).andExpect(jsonPath(REFEREE_ID).value(profile));
        mvc.perform(write(match.id(), previous, UserRole.ROLE_REFEREE, ZERO_SCORE)).andExpect(status().isForbidden());
        mvc.perform(write(match.id(), referee, UserRole.ROLE_REFEREE, ZERO_SCORE)).andExpect(status().isNoContent());

        assertThat(storedScore(match.id())).containsExactly(0, 0);
    }

    @Test
    void preservesAssignmentAfterRejectedRequests() throws Exception {
        var match = publish("assignment-errors", now().plusDays(1));
        String owner = bearer(match.owner(), UserRole.ROLE_ORGANIZER);
        String outsider = bearer(fixtures.organizer("other-organizer"), UserRole.ROLE_ORGANIZER);
        long user = fixtures.user("appointed");
        int original = fixtures.eligibleReferee(user);
        long candidate = fixtures.user("candidate");
        int replacement = fixtures.eligibleReferee(candidate);
        int withoutRole = fixtures.refereeProfile(fixtures.user("without-role"));
        mvc.perform(assign(match.id(), original, owner)).andExpect(status().isNoContent());

        mvc.perform(assign(Long.MAX_VALUE, replacement, owner)).andExpect(status().isNotFound())
                .andExpect(jsonPath(DETAIL).value("MATCH_NOT_FOUND"));
        mvc.perform(assign(match.id(), Integer.MAX_VALUE, owner)).andExpect(status().isNotFound())
                .andExpect(jsonPath(DETAIL).value("REFEREE_NOT_FOUND"));
        mvc.perform(assign(match.id(), withoutRole, owner)).andExpect(status().isConflict())
                .andExpect(jsonPath(DETAIL).value("REFEREE_ROLE_REQUIRED"));
        mvc.perform(assign(match.id(), replacement, outsider)).andExpect(status().isForbidden());
        mvc.perform(assign(match.id(), replacement, bearer(match.owner(), UserRole.ROLE_USER)))
                .andExpect(status().isForbidden());
        mvc.perform(MatchRefereeRequests.assign(match.id(), replacement)).andExpect(status().isUnauthorized());
        mvc.perform(assign(0, replacement, owner)).andExpect(status().isBadRequest());
        mvc.perform(assign(match.id(), 0, owner)).andExpect(status().isBadRequest());
        mvc.perform(assign(match.id(), replacement, owner).content("{}")).andExpect(status().isBadRequest());

        mvc.perform(get(CARD, match.id()).header(HttpHeaders.AUTHORIZATION, owner)).andExpect(status().isOk())
                .andExpect(jsonPath(REFEREE_ID).value(original));
        assertThat(user).isNotEqualTo((long) original);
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
        String invalidScore =
                "{\"firstTeamScore\":-1,\"secondTeamScore\":0,\"result\":\"SECOND_TEAM_WIN_REGULATION\"}";
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER, invalidScore))
                .andExpect(status().isBadRequest());
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER,
                "{\"firstTeamScore\":0,\"secondTeamScore\":0}")).andExpect(status().isBadRequest());
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER,
                "{\"firstTeamScore\":0,\"secondTeamScore\":0,\"result\":\"OTHER\"}")).andExpect(status().isBadRequest());
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER,
                "{\"firstTeamScore\":0,\"secondTeamScore\":0,\"result\":6}")).andExpect(status().isBadRequest());

        assertThat(storedScore(match.id())).isEmpty();
    }

    @Test
    void rejects_an_outcome_that_does_not_match_the_score() throws Exception {
        var match = publish("invalid-outcome", now().minusHours(1));
        String invalidOutcome =
                "{\"firstTeamScore\":0,\"secondTeamScore\":0,\"result\":\"FIRST_TEAM_WIN_REGULATION\"}";
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER, invalidOutcome))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(DETAIL).value("MATCH_SCORE_OUTCOME_MISMATCH"));
        assertThat(storedScore(match.id())).isEmpty();
    }

    @Test
    void updates_the_outcome_when_the_score_is_unchanged() throws Exception {
        var match = publish("corrected-outcome", now().minusHours(1));
        String penaltyWin =
                "{\"firstTeamScore\":0,\"secondTeamScore\":0,\"result\":\"SECOND_TEAM_WIN_PENALTIES\"}";

        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER, ZERO_SCORE))
                .andExpect(status().isNoContent());
        mvc.perform(write(match.id(), match.owner(), UserRole.ROLE_ORGANIZER, penaltyWin))
                .andExpect(status().isNoContent());

        assertThat(jdbc.sql(
                """
                SELECT result FROM matches
                WHERE match_id = :match AND first_team_score = 0 AND second_team_score = 0
                    AND result_confirmed_at IS NOT NULL
                """).param(MATCH_PARAMETER, match.id()).query(String.class).optional())
                .contains("SECOND_TEAM_WIN_PENALTIES");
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

    private void addOwnGoal(long matchId) {
        long player = jdbc.sql("INSERT INTO players (user_id) VALUES (:user) RETURNING player_id")
                .param("user", fixtures.user("result-scorer")).query(Long.class).single();
        jdbc.sql(
                """
                INSERT INTO tournament_team_roster_players (tournament_id, team_id, player_id)
                SELECT tournament_id, first_team_id, :player FROM matches WHERE match_id = :match
                """).param("player", player).param(MATCH_PARAMETER, matchId).update();
        jdbc.sql(
                """
                INSERT INTO match_events (match_id, player_id, type, description)
                VALUES (:match, :player, 'OWN_GOAL', 'Own goal')
                """).param(MATCH_PARAMETER, matchId).param("player", player).update();
    }

    private static MockHttpServletRequestBuilder assign(long matchId, int profileId, String auth) {
        return MatchRefereeRequests.assign(matchId, profileId).header(HttpHeaders.AUTHORIZATION, auth);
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
        fixtures.eligibleReferee(user);
        return user;
    }

    private MockHttpServletRequestBuilder write(long match, long user, UserRole role, String score) {
        return put(PATH, match).header(HttpHeaders.AUTHORIZATION, bearer(user, role))
                .contentType(MediaType.APPLICATION_JSON).content(score);
    }

    private String bearer(long user, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(user, "result-editor", Set.of(role)));
    }

    private static OffsetDateTime now() {
        return OffsetDateTime.now(ZoneOffset.UTC);
    }

    private record PublishedMatch(long id, long owner) {
    }
}
