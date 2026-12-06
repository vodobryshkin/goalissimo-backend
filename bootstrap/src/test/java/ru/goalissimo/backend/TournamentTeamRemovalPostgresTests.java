package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotParticipatingException;
import ru.goalissimo.backend.tournaments.application.port.in.RemoveTournamentTeamInPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;

// Проверяем результат сценария и сохранённые строки независимо друг от друга.
@Testcontainers
@SpringBootTest
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentTeamRemovalPostgresTests {

    private static final String SHARED_TEAM = "Север";
    private static final String RETAINED_TEAM = "Юг";
    private static final String TEAM_ID = "teamId";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final JdbcClient jdbc;
    private final RemoveTournamentTeamInPort removals;

    @MockitoSpyBean
    private TournamentTeamsOutPort teamStore;

    @Autowired
    TournamentTeamRemovalPostgresTests(JdbcClient jdbc, RemoveTournamentTeamInPort removals) {
        this.jdbc = jdbc;
        this.removals = removals;
    }

    @Test
    void removes_only_the_selected_membership_and_keeps_the_team_and_its_other_memberships() {
        long userId = organizer("removal-shared-team");
        long tournamentId = tournament(userId);
        long otherTournamentId = tournament(userId);
        long sharedTeamId = team(SHARED_TEAM);
        long retainedTeamId = team(RETAINED_TEAM);
        enroll(tournamentId, sharedTeamId);
        enroll(tournamentId, retainedTeamId);
        enroll(otherTournamentId, sharedTeamId);

        var participants = removals.remove(userId, tournamentId, sharedTeamId);

        assertThat(participants).containsExactly(new TournamentTeam(retainedTeamId, RETAINED_TEAM));
        assertThat(tournamentsOf(sharedTeamId)).containsExactly(otherTournamentId);
        assertThat(jdbc.sql("SELECT title FROM teams WHERE team_id = :teamId")
                .param(TEAM_ID, sharedTeamId).query(String.class).optional()).contains(SHARED_TEAM);
    }

    @Test
    void rejects_removal_when_the_team_participates_only_in_another_tournament() {
        long userId = organizer("removal-foreign-membership");
        long tournamentId = tournament(userId);
        long otherTournamentId = tournament(userId);
        long teamId = team("Восток");
        enroll(otherTournamentId, teamId);

        var failure = catchThrowable(() -> removals.remove(userId, tournamentId, teamId));

        assertThat(failure).isExactlyInstanceOf(TournamentTeamNotParticipatingException.class)
                .hasMessage("TEAM_NOT_IN_TOURNAMENT");
        assertThat(tournamentsOf(teamId)).containsExactly(otherTournamentId);
    }

    @Test
    void rolls_back_the_removal_when_reading_the_updated_roster_fails() {
        long userId = organizer("removal-rollback");
        long tournamentId = tournament(userId);
        long teamId = team("Запад");
        enroll(tournamentId, teamId);
        var readFailure = new IllegalStateException("ROSTER_READ_FAILED");
        Mockito.doThrow(readFailure).when(teamStore).findParticipants(tournamentId);

        var failure = catchThrowable(() -> removals.remove(userId, tournamentId, teamId));

        assertThat(failure).hasCause(readFailure);
        assertThat(tournamentsOf(teamId)).containsExactly(tournamentId);
    }

    private long organizer(String username) {
        long userId = jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", username).query(Long.class).single();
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

    private void enroll(long tournamentId, long teamId) {
        jdbc.sql("INSERT INTO teams_tournaments (tournament_id, team_id) VALUES (:tournamentId, :teamId)")
                .param("tournamentId", tournamentId).param(TEAM_ID, teamId).update();
    }

    private List<Long> tournamentsOf(long teamId) {
        return jdbc.sql("SELECT tournament_id FROM teams_tournaments WHERE team_id = :teamId ORDER BY tournament_id")
                .param(TEAM_ID, teamId).query(Long.class).list();
    }
}
