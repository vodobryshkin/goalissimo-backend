package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.exception.TournamentApplicationForbiddenException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.SubmitTournamentApplicationInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;

// Проверяем ответ сценария и записи в PostgreSQL независимо друг от друга.
@Testcontainers
@SpringBootTest
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentTeamApplicationPostgresTests {

    private static final String TOURNAMENT_ID = "tournamentId";
    private static final String TEAM_ID = "teamId";
    private static final String COACH_ID = "coachId";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final JdbcClient jdbc;
    private final SubmitTournamentApplicationInPort applications;
    private final TournamentTeamsInPort teams;

    @Autowired
    TournamentTeamApplicationPostgresTests(
            JdbcClient jdbc, SubmitTournamentApplicationInPort applications, TournamentTeamsInPort teams
    ) {
        this.jdbc = jdbc;
        this.applications = applications;
        this.teams = teams;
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

        assertThat(application.getTournamentId()).isEqualTo(tournamentId);
        assertThat(application.getTeamId()).isEqualTo(teamId);
        assertThat(applicationIds(tournamentId, teamId)).containsExactly(application.getId());
        assertThat(participatedAfterSubmission).isFalse();
        assertThat(roster).extracting(TournamentTeam::getId).containsExactly(teamId);
    }

    @Test
    void returns_the_existing_application_on_retry() {
        long tournamentId = tournament(organizer("entry-retry-organizer"));
        long coachUserId = user("entry-retry-coach");
        long teamId = team("Восток");
        confirmCoach(coachProfile(coachUserId), teamId);
        var application = applications.submit(coachUserId, tournamentId, teamId);

        var retry = applications.submit(coachUserId, tournamentId, teamId);

        assertThat(retry).isEqualTo(application);
        assertThat(applicationIds(tournamentId, teamId)).containsExactly(application.getId());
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
            assertThat(secondApplication).isEqualTo(firstApplication);
            assertThat(applicationIds(tournamentId, teamId)).containsExactly(firstApplication.getId());
        }
    }

    @Test
    void rejects_a_missing_tournament() {
        long coachUserId = user("entry-missing-tournament-coach");
        long teamId = team("Юг");
        confirmCoach(coachProfile(coachUserId), teamId);
        long missingTournament = Long.MAX_VALUE;

        var failure = catchThrowable(() -> applications.submit(coachUserId, missingTournament, teamId));

        assertThat(failure).isExactlyInstanceOf(TournamentNotFoundException.class);
        assertThat(applicationIds(missingTournament, teamId)).isEmpty();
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

        var failure = catchThrowable(() -> applications.submit(coachUserId, tournamentId, pendingTeam));

        assertThat(failure).isExactlyInstanceOf(TournamentApplicationForbiddenException.class);
        assertThat(applicationIds(tournamentId, pendingTeam)).isEmpty();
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
