package ru.goalissimo.backend;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.exception.TournamentApplicationForbiddenException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.SubmitTournamentApplicationInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

// Проверяем ответ сценария и записи в PostgreSQL независимо друг от друга.
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentTeamApplicationPostgresTests {

    private static final String TOURNAMENT_ID = "tournamentId";
    private static final String TEAM_ID = "teamId";
    private static final String COACH_ID = "coachId";
    private static final String ERROR_DETAIL = "$.detail";
    private static final String INVALID_REQUEST = "INVALID_TOURNAMENT_APPLICATION_REQUEST";
    private static final String REQUEST_BODY = "{\"teamId\":%d}";
    private static final String AUTHORIZATION = "Authorization";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final JdbcClient jdbc;
    private final SubmitTournamentApplicationInPort applications;
    private final TournamentTeamsInPort teams;
    private final MockMvc mvc;
    private final JwtAccessTokenIssuer issuer;

    @Autowired
    TournamentTeamApplicationPostgresTests(
            JdbcClient jdbc, SubmitTournamentApplicationInPort applications, TournamentTeamsInPort teams,
            MockMvc mvc, JwtAccessTokenIssuer issuer
    ) {
        this.jdbc = jdbc;
        this.applications = applications;
        this.teams = teams;
        this.mvc = mvc;
        this.issuer = issuer;
    }

    @Test
    void saves_the_application_and_leaves_the_roster_to_the_organizer() {
        long organizer = organizer("entry-roster-organizer");
        long tournamentId = tournament(organizer);
        long coachUserId = user("entry-roster-coach");
        long teamId = team("Север");
        confirmCoach(coachProfile(coachUserId), teamId);

        var application = applications.submit(coachUserId, tournamentId, teamId);
        boolean participatedAfterSubmission = participates(tournamentId, teamId);
        var roster = teams.add(organizer, tournamentId, teamId);

        Assertions.assertThat(application.getTournamentId()).isEqualTo(tournamentId);
        Assertions.assertThat(application.getTeamId()).isEqualTo(teamId);
        Assertions.assertThat(applicationIds(tournamentId, teamId)).containsExactly(application.getId());
        Assertions.assertThat(participatedAfterSubmission).isFalse();
        Assertions.assertThat(roster).extracting(TournamentTeam::getId).containsExactly(teamId);
    }

    @Test
    void returns_the_existing_application_on_retry() {
        long tournamentId = tournament(organizer("entry-retry-organizer"));
        long coachUserId = user("entry-retry-coach");
        long teamId = team("Восток");
        confirmCoach(coachProfile(coachUserId), teamId);
        var application = applications.submit(coachUserId, tournamentId, teamId);

        var retry = applications.submit(coachUserId, tournamentId, teamId);

        Assertions.assertThat(retry).isEqualTo(application);
        Assertions.assertThat(applicationIds(tournamentId, teamId)).containsExactly(application.getId());
    }

    @Test
    void concurrent_submissions_return_one_application() throws Exception {
        // Arrange
        long tournamentId = tournament(organizer("entry-concurrent-organizer"));
        long coachUserId = user("entry-concurrent-coach");
        long teamId = team("Запад");
        confirmCoach(coachProfile(coachUserId), teamId);
        var ready = new CyclicBarrier(2);

        // Act
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                ready.await(10, TimeUnit.SECONDS);
                return applications.submit(coachUserId, tournamentId, teamId);
            });
            var second = executor.submit(() -> {
                ready.await(10, TimeUnit.SECONDS);
                return applications.submit(coachUserId, tournamentId, teamId);
            });
            var firstApplication = first.get(20, TimeUnit.SECONDS);
            var secondApplication = second.get(20, TimeUnit.SECONDS);

            // Assert
            Assertions.assertThat(secondApplication).isEqualTo(firstApplication);
            Assertions.assertThat(applicationIds(tournamentId, teamId)).containsExactly(firstApplication.getId());
        }
    }

    @Test
    void rejects_a_missing_tournament() {
        long coachUserId = user("entry-missing-tournament-coach");
        long teamId = team("Юг");
        confirmCoach(coachProfile(coachUserId), teamId);
        long missingTournament = Long.MAX_VALUE;

        var failure = Assertions.catchThrowable(() -> applications.submit(coachUserId, missingTournament, teamId));

        Assertions.assertThat(failure).isExactlyInstanceOf(TournamentNotFoundException.class);
        Assertions.assertThat(applicationIds(missingTournament, teamId)).isEmpty();
    }

    @Test
    void rejects_an_application_for_a_team_whose_coach_assignment_is_pending() {
        long tournamentId = tournament(organizer("entry-pending-organizer"));
        long coachUserId = user("entry-pending-coach");
        long coachId = coachProfile(coachUserId);
        long pendingTeam = team("Ожидающая команда");
        confirmCoach(coachId, team("Подтверждённая команда"));
        jdbc.sql("INSERT INTO coach_team_requests (coach_id, team_id) VALUES (:coachId, :teamId)")
                .param(COACH_ID, coachId).param(TEAM_ID, pendingTeam).update();

        var failure = Assertions.catchThrowable(() -> applications.submit(coachUserId, tournamentId, pendingTeam));

        Assertions.assertThat(failure).isExactlyInstanceOf(TournamentApplicationForbiddenException.class);
        Assertions.assertThat(applicationIds(tournamentId, pendingTeam)).isEmpty();
    }

    @Test
    void http_registers_the_application_and_returns_the_same_id_on_retry() throws Exception {
        long tournamentId = tournament(organizer("entry-http-organizer"));
        long coachUserId = user("entry-http-coach");
        long teamId = team("Команда тренера");
        confirmCoach(coachProfile(coachUserId), teamId);
        var request = submission(tournamentId, REQUEST_BODY.formatted(teamId))
                .header(AUTHORIZATION, bearer(coachUserId, UserRole.ROLE_COACH));

        var first = mvc.perform(request);
        final var retry = mvc.perform(request);

        first.andExpect(MockMvcResultMatchers.status().isOk());
        var ids = applicationIds(tournamentId, teamId);
        Assertions.assertThat(ids).hasSize(1);
        first.andExpect(MockMvcResultMatchers.jsonPath("$.id").value(ids.getFirst()))
                .andExpect(MockMvcResultMatchers.jsonPath("$.tournamentId").value(tournamentId))
                .andExpect(MockMvcResultMatchers.jsonPath("$.teamId").value(teamId));
        retry.andExpect(MockMvcResultMatchers.status().isOk())
                .andExpect(MockMvcResultMatchers.content().json(first.andReturn().getResponse().getContentAsString()));
        Assertions.assertThat(participates(tournamentId, teamId)).isFalse();
    }

    @Test
    void http_requires_authentication_and_the_coach_role() throws Exception {
        long tournamentId = tournament(organizer("entry-http-access-organizer"));
        long coachUserId = user("entry-http-access-coach");
        long teamId = team("Команда для проверки доступа");
        confirmCoach(coachProfile(coachUserId), teamId);
        var request = submission(tournamentId, REQUEST_BODY.formatted(teamId));

        var anonymous = mvc.perform(request);
        var withoutRole = mvc.perform(request.header(AUTHORIZATION,
                bearer(coachUserId, UserRole.ROLE_USER)));

        anonymous.andExpect(MockMvcResultMatchers.status().isUnauthorized());
        withoutRole.andExpect(MockMvcResultMatchers.status().isForbidden());
        Assertions.assertThat(applicationIds(tournamentId, teamId)).isEmpty();
    }

    @Test
    void http_rejects_an_unconfirmed_coach_and_a_missing_tournament() throws Exception {
        long tournamentId = tournament(organizer("entry-http-lookup-organizer"));
        long coachUserId = user("entry-http-lookup-coach");
        long ownTeamId = team("Своя команда");
        long otherTeamId = team("Чужая команда");
        confirmCoach(coachProfile(coachUserId), ownTeamId);
        String auth = bearer(coachUserId, UserRole.ROLE_COACH);

        var forbidden = mvc.perform(submission(tournamentId, REQUEST_BODY.formatted(otherTeamId))
                .header(AUTHORIZATION, auth));
        var missing = mvc.perform(submission(Long.MAX_VALUE, REQUEST_BODY.formatted(ownTeamId))
                .header(AUTHORIZATION, auth));

        forbidden.andExpect(MockMvcResultMatchers.status().isForbidden())
                .andExpect(MockMvcResultMatchers.jsonPath(ERROR_DETAIL).value("TEAM_APPLICATION_FORBIDDEN"));
        missing.andExpect(MockMvcResultMatchers.status().isNotFound())
                .andExpect(MockMvcResultMatchers.jsonPath(ERROR_DETAIL).value("TOURNAMENT_NOT_FOUND"));
        Assertions.assertThat(applicationIds(tournamentId, otherTeamId)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        "zero-tournament-id, 0, {\"teamId\":1}",
        "invalid-tournament-id, bad-id, {\"teamId\":1}",
        "missing-team-id, 1, {}",
        "zero-team-id, 1, {\"teamId\":0}",
        "malformed-body, 1, {"
    })
    void http_rejects_invalid_tournament_and_team_ids_or_malformed_body(
            String scenario, String tournamentId, String body
    ) throws Exception {
        String auth = bearer(user("entry-http-" + scenario), UserRole.ROLE_COACH);

        var response = mvc.perform(submission(tournamentId, body).header(AUTHORIZATION, auth));

        Assertions.assertThat(response.andReturn().getResponse().getStatus()).isEqualTo(400);
        response.andExpect(MockMvcResultMatchers.content().contentType("application/problem+json"))
                .andExpect(MockMvcResultMatchers.jsonPath(ERROR_DETAIL).value(INVALID_REQUEST));
    }

    private MockHttpServletRequestBuilder submission(Object tournamentId, String body) {
        return MockMvcRequestBuilders.post("/api/v1/tournaments/{tournamentId}/team-applications", tournamentId)
                .contentType("application/json").content(body);
    }

    private String bearer(long userId, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(userId, "application-test", Set.of(role)));
    }

    private long user(String username) {
        return jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", username).query(Long.class).single();
    }

    private long coachProfile(long userId) {
        return jdbc.sql(
                """
                INSERT INTO coaches (user_id, coach_qualification_level) VALUES (:userId, 'C') RETURNING coach_id
                """).param("userId", userId).query(Long.class).single();
    }

    private void confirmCoach(long coachId, long teamId) {
        jdbc.sql("INSERT INTO teams_coaches (coach_id, team_id) VALUES (:coachId, :teamId)")
                .param(COACH_ID, coachId).param(TEAM_ID, teamId).update();
    }

    private long organizer(String username) {
        long userId = user(username);
        jdbc.sql("INSERT INTO organizers (user_id) VALUES (:id)").param("id", userId).update();
        return userId;
    }

    private long tournament(long userId) {
        return jdbc.sql(
                """
                INSERT INTO tournaments (organizer_id, title, tournament_type, players_per_team, planned_team_count)
                SELECT organizer_id, 'Кубок', 'CUP', 7, 16 FROM organizers WHERE user_id = :userId
                RETURNING tournament_id
                """).param("userId", userId).query(Long.class).single();
    }

    private long team(String title) {
        return jdbc.sql("INSERT INTO teams (title) VALUES (:title) RETURNING team_id")
                .param("title", title).query(Long.class).single();
    }

    private boolean participates(long tournamentId, long teamId) {
        return jdbc.sql(
                """
                SELECT EXISTS (SELECT 1 FROM teams_tournaments WHERE tournament_id = :tournamentId AND team_id = :teamId)
                """).param(TOURNAMENT_ID, tournamentId).param(TEAM_ID, teamId).query(Boolean.class).single();
    }

    private List<Long> applicationIds(long tournamentId, long teamId) {
        return jdbc.sql(
                """
                SELECT application_id FROM tournament_team_applications
                WHERE tournament_id = :tournamentId AND team_id = :teamId
                """).param(TOURNAMENT_ID, tournamentId).param(TEAM_ID, teamId).query(Long.class).list();
    }
}
