package ru.goalissimo.backend;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.Assertions;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class TournamentTeamsHttpTests {

    private static final String TEAMS_PATH = "/api/v1/tournaments/{tournamentId}/teams";
    private static final String TEAM_PATH = TEAMS_PATH + "/{teamId}";
    private static final long MISSING_ID = Long.MAX_VALUE;
    private static final LocalDate PAST_START = LocalDate.of(2000, 1, 1);
    private static final String TOURNAMENT_ID = "tournamentId";
    private static final String TEAM_ID = "teamId";
    private static final String FIRST_TEAM_ID = "$[0].id";
    private static final String ERROR_DETAIL = "$.detail";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final TournamentTeamsInPort tournamentTeams;

    @MockitoSpyBean
    private TournamentTeamsOutPort teamStore;

    @Autowired
    TournamentTeamsHttpTests(MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer, TournamentTeamsInPort teams) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.tournamentTeams = teams;
    }

    @Test
    void lists_the_roster_and_available_teams_and_returns_the_current_roster_on_retry() throws Exception {
        // Arrange
        long userId = organizer("teams-roster");
        long tournamentId = tournament(userId, null);
        long otherTournament = tournament(userId, null);
        long first = team("Север");
        long second = team("Юг");
        String authorization = bearer(userId, UserRole.ROLE_ORGANIZER);
        mvc.perform(add(otherTournament, first, authorization)).andExpect(status().isOk());

        // Act
        var initial = mvc.perform(selection(tournamentId, authorization));
        var added = mvc.perform(add(tournamentId, first, authorization));
        mvc.perform(add(tournamentId, second, authorization)).andExpect(status().isOk());
        var retry = mvc.perform(add(tournamentId, first, authorization));
        var selection = mvc.perform(selection(tournamentId, authorization));

        // Assert
        initial.andExpect(status().isOk()).andExpect(jsonPath("$.participants").isEmpty())
                .andExpect(jsonPath("$.availableTeams[*].id", Matchers.hasItem(Math.toIntExact(first))));
        added.andExpect(status().isOk()).andExpect(jsonPath(FIRST_TEAM_ID).value(first))
                .andExpect(jsonPath("$[0].title").value("Север"));
        retry.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath(FIRST_TEAM_ID).value(first)).andExpect(jsonPath("$[1].id").value(second));
        selection.andExpect(status().isOk()).andExpect(jsonPath("$.participants.length()").value(2))
                .andExpect(jsonPath("$.availableTeams[*].id", Matchers.not(Matchers.hasItem(Math.toIntExact(first)))));
        Assertions.assertThat(memberships(tournamentId, first)).isOne();
    }

    @Test
    void concurrent_requests_for_the_same_team_both_succeed_with_one_membership() throws Exception {
        // Arrange
        long userId = organizer("teams-concurrent");
        long tournamentId = tournament(userId, null);
        long teamId = team("Одновременное добавление");
        String authorization = bearer(userId, UserRole.ROLE_ORGANIZER);
        var ready = new CyclicBarrier(2);

        // Act
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                ready.await(10, TimeUnit.SECONDS);
                return mvc.perform(add(tournamentId, teamId, authorization));
            });
            var second = executor.submit(() -> {
                ready.await(10, TimeUnit.SECONDS);
                return mvc.perform(add(tournamentId, teamId, authorization));
            });

            var firstResponse = first.get(20, TimeUnit.SECONDS);
            var secondResponse = second.get(20, TimeUnit.SECONDS);

            // Assert
            firstResponse.andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath(FIRST_TEAM_ID).value(teamId));
            secondResponse.andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath(FIRST_TEAM_ID).value(teamId));
        }
        Assertions.assertThat(memberships(tournamentId, teamId)).isOne();
    }

    @Test
    void rejects_addition_after_start_and_keeps_the_roster_visible() throws Exception {
        // Arrange
        long userId = organizer("teams-started");
        long tournamentId = tournament(userId, PAST_START);
        long existing = team("Участник");
        long candidate = team("Кандидат");
        String authorization = bearer(userId, UserRole.ROLE_ORGANIZER);
        enroll(tournamentId, existing);

        // Act
        var addition = mvc.perform(add(tournamentId, candidate, authorization));
        var retry = mvc.perform(add(tournamentId, existing, authorization));
        var selection = mvc.perform(selection(tournamentId, authorization));

        // Assert
        addition.andExpect(status().isConflict()).andExpect(jsonPath(ERROR_DETAIL).value("TOURNAMENT_ALREADY_STARTED"));
        retry.andExpect(status().isConflict());
        selection.andExpect(status().isOk()).andExpect(jsonPath("$.participants[0].id").value(existing))
                .andExpect(jsonPath("$.availableTeams").isEmpty());
        Assertions.assertThat(memberships(tournamentId, candidate)).isZero();
    }

    @Test
    void restricts_both_operations_to_the_tournament_organizer_with_the_required_role() throws Exception {
        // Arrange
        long owner = organizer("teams-owner");
        long another = organizer("teams-other-organizer");
        long tournamentId = tournament(owner, null);
        long teamId = team("Закрытый состав");
        String noRole = bearer(owner, UserRole.ROLE_USER);
        String notOwner = bearer(another, UserRole.ROLE_ORGANIZER);

        // Act
        var anonymous = mvc.perform(MockMvcRequestBuilders.put(TEAM_PATH, tournamentId, teamId));
        var noRoleRead = mvc.perform(selection(tournamentId, noRole));
        var noRoleWrite = mvc.perform(add(tournamentId, teamId, noRole));
        final var foreignRead = mvc.perform(selection(tournamentId, notOwner));
        final var foreignWrite = mvc.perform(add(tournamentId, teamId, notOwner));

        // Assert
        anonymous.andExpect(status().isUnauthorized());
        noRoleRead.andExpect(status().isForbidden());
        noRoleWrite.andExpect(status().isForbidden());
        foreignRead.andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_DETAIL).value("TOURNAMENT_ORGANIZER_MISMATCH"));
        foreignWrite.andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_DETAIL).value("TOURNAMENT_ORGANIZER_MISMATCH"));
        Assertions.assertThat(memberships(tournamentId, teamId)).isZero();
    }

    @Test
    void reports_missing_entities_and_rejects_invalid_path_parameters() throws Exception {
        // Arrange
        long userId = organizer("teams-missing");
        long tournamentId = tournament(userId, null);
        String authorization = bearer(userId, UserRole.ROLE_ORGANIZER);

        // Act
        var tournament = mvc.perform(selection(MISSING_ID, authorization));
        var team = mvc.perform(add(tournamentId, MISSING_ID, authorization));
        var invalid = mvc.perform(add(tournamentId, 0, authorization));

        // Assert
        tournament.andExpect(status().isNotFound()).andExpect(jsonPath(ERROR_DETAIL).value("TOURNAMENT_NOT_FOUND"));
        team.andExpect(status().isNotFound()).andExpect(jsonPath(ERROR_DETAIL).value("TEAM_NOT_FOUND"));
        invalid.andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_DETAIL).value("INVALID_TOURNAMENT_TEAMS_REQUEST"));
        Assertions.assertThat(memberships(tournamentId, MISSING_ID)).isZero();
    }

    @Test
    void removes_a_team_and_returns_the_updated_roster_even_when_empty() throws Exception {
        // Arrange
        long userId = organizer("teams-delete-roster");
        long tournamentId = tournament(userId, null);
        long removed = team("Исключаемая команда");
        long retained = team("Оставшаяся команда");
        enroll(tournamentId, removed);
        enroll(tournamentId, retained);
        String authorization = bearer(userId, UserRole.ROLE_ORGANIZER);

        // Act
        var beforeDeletion = mvc.perform(selection(tournamentId, authorization));
        var updated = mvc.perform(remove(tournamentId, removed, authorization));
        var empty = mvc.perform(remove(tournamentId, retained, authorization));

        // Assert
        beforeDeletion.andExpect(status().isOk()).andExpect(jsonPath("$.participants[0].id").value(removed));
        updated.andExpect(status().isOk()).andExpect(jsonPath(FIRST_TEAM_ID).value(retained))
                .andExpect(jsonPath("$[0].title").value("Оставшаяся команда"));
        empty.andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        Assertions.assertThat(memberships(tournamentId, removed)).isZero();
    }

    @Test
    void denies_removal_without_the_organizer_role_or_ownership() throws Exception {
        // Arrange
        long owner = organizer("teams-delete-owner");
        long foreignOrganizer = organizer("teams-delete-foreign");
        long noProfile = user("teams-delete-no-profile");
        long tournamentId = tournament(owner, null);
        long teamId = team("Команда для проверки доступа");
        enroll(tournamentId, teamId);

        // Act
        var anonymous = mvc.perform(MockMvcRequestBuilders.delete(TEAM_PATH, tournamentId, teamId));
        var noRole = mvc.perform(remove(tournamentId, teamId, bearer(owner, UserRole.ROLE_USER)));
        final var foreign = mvc.perform(remove(tournamentId, teamId, bearer(foreignOrganizer, UserRole.ROLE_ORGANIZER)));
        final var missingProfile = mvc.perform(remove(tournamentId, teamId, bearer(noProfile, UserRole.ROLE_ORGANIZER)));

        // Assert
        anonymous.andExpect(status().isUnauthorized());
        noRole.andExpect(status().isForbidden());
        foreign.andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_DETAIL).value("TOURNAMENT_ORGANIZER_MISMATCH"));
        missingProfile.andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_DETAIL).value("ORGANIZER_PROFILE_NOT_FOUND"));
        Assertions.assertThat(memberships(tournamentId, teamId)).isOne();
    }

    @Test
    void rejects_removal_from_a_tournament_that_has_started() throws Exception {
        long userId = organizer("teams-delete-started");
        long tournamentId = tournament(userId, PAST_START);
        long teamId = team("Участник начавшегося турнира");
        enroll(tournamentId, teamId);

        var result = mvc.perform(remove(tournamentId, teamId, bearer(userId, UserRole.ROLE_ORGANIZER)));

        result.andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_DETAIL).value("TOURNAMENT_ALREADY_STARTED"));
        Assertions.assertThat(memberships(tournamentId, teamId)).isOne();
    }

    @Test
    void reports_missing_tournaments_and_memberships_and_invalid_removal_parameters() throws Exception {
        long userId = organizer("teams-delete-missing");
        long tournamentId = tournament(userId, null);
        long teamId = team("Команда вне состава");
        String authorization = bearer(userId, UserRole.ROLE_ORGANIZER);

        var missingTournament = mvc.perform(remove(MISSING_ID, teamId, authorization));
        var missingMembership = mvc.perform(remove(tournamentId, teamId, authorization));
        var invalid = mvc.perform(remove(tournamentId, 0, authorization));

        missingTournament.andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_DETAIL).value("TOURNAMENT_NOT_FOUND"));
        missingMembership.andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_DETAIL).value("TEAM_NOT_IN_TOURNAMENT"));
        invalid.andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_DETAIL).value("INVALID_TOURNAMENT_TEAMS_REQUEST"));
        Assertions.assertThat(memberships(tournamentId, teamId)).isZero();
    }

    // Проверяем причину отказа и фактический откат вставки в PostgreSQL.
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    @Test
    void rolls_back_the_insert_when_reading_the_updated_roster_fails() {
        long userId = organizer("teams-rollback");
        long tournamentId = tournament(userId, null);
        long teamId = team("Откат добавления");
        var readFailure = new IllegalStateException("ROSTER_READ_FAILED");
        Mockito.doThrow(readFailure).when(teamStore).findParticipants(tournamentId);

        var failure = Assertions.catchThrowable(() -> tournamentTeams.add(userId, tournamentId, teamId));

        Assertions.assertThat(failure).hasCause(readFailure);
        Assertions.assertThat(memberships(tournamentId, teamId)).isZero();
    }

    private long organizer(String username) {
        long userId = user(username);
        jdbc.sql("INSERT INTO organizers (user_id) VALUES (:id)").param("id", userId).update();
        return userId;
    }

    private long user(String username) {
        return jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", username).query(Long.class).single();
    }

    private long tournament(long userId, LocalDate start) {
        return jdbc.sql(
                """
                INSERT INTO tournaments (organizer_id, title, tournament_type, players_per_team,
                                         planned_team_count, start_date)
                SELECT organizer_id, 'Кубок', 'CUP', 7, 16, :start FROM organizers WHERE user_id = :userId
                RETURNING tournament_id
                """).param("userId", userId).param("start", start).query(Long.class).single();
    }

    private long team(String title) {
        return jdbc.sql("INSERT INTO teams (title) VALUES (:title) RETURNING team_id")
                .param("title", title).query(Long.class).single();
    }

    private void enroll(long tournamentId, long teamId) {
        jdbc.sql("INSERT INTO teams_tournaments (tournament_id, team_id) VALUES (:tournamentId, :teamId)")
                .param(TOURNAMENT_ID, tournamentId).param(TEAM_ID, teamId).update();
    }

    private long memberships(long tournamentId, long teamId) {
        return jdbc.sql("SELECT count(*) FROM teams_tournaments WHERE tournament_id = :tournamentId AND team_id = :teamId")
                .param(TOURNAMENT_ID, tournamentId).param(TEAM_ID, teamId).query(Long.class).single();
    }

    private String bearer(long userId, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(userId, "teams-test", Set.of(role)));
    }

    private MockHttpServletRequestBuilder add(long tournamentId, long teamId, String authorization) {
        return MockMvcRequestBuilders.put(TEAM_PATH, tournamentId, teamId)
                .header(HttpHeaders.AUTHORIZATION, authorization);
    }

    private MockHttpServletRequestBuilder remove(long tournamentId, long teamId, String authorization) {
        return MockMvcRequestBuilders.delete(TEAM_PATH, tournamentId, teamId)
                .header(HttpHeaders.AUTHORIZATION, authorization);
    }

    private MockHttpServletRequestBuilder selection(long tournamentId, String authorization) {
        return MockMvcRequestBuilders.get(TEAMS_PATH, tournamentId).header(HttpHeaders.AUTHORIZATION, authorization);
    }
}
