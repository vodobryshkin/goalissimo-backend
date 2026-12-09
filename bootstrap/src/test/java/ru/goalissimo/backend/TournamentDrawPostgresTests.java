package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import ru.goalissimo.backend.tournaments.application.dto.DrawPhase;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.application.port.in.FindConfirmedTournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.RemoveTournamentTeamInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;

@SpringBootTest
@Testcontainers
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentDrawPostgresTests {

    private static final String TOURNAMENT_PARAM = "tournament";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final JdbcClient jdbc;
    private final TournamentDrawInPort draws;
    private final FindConfirmedTournamentDrawInPort schedule;
    private final TournamentTeamsInPort teams;
    private final RemoveTournamentTeamInPort removals;

    @Autowired
    TournamentDrawPostgresTests(
            JdbcClient jdbc, TournamentDrawInPort draws, FindConfirmedTournamentDrawInPort schedule,
            TournamentTeamsInPort teams, RemoveTournamentTeamInPort removals
    ) {
        this.jdbc = jdbc;
        this.draws = draws;
        this.schedule = schedule;
        this.teams = teams;
        this.removals = removals;
    }

    @Test
    void persists_pots_and_the_draft_before_releasing_the_confirmed_result_to_scheduling() {
        long owner = organizer("draw-workflow-owner");
        long tournamentId = tournament(owner, "CUP_WITH_GROUP_STAGE", 2);
        var participants = participants(tournamentId, 4);
        var ratings = Map.of(participants.get(0), 40, participants.get(1), 30,
                participants.get(2), 20, participants.get(3), 10);

        var pots = draws.start(owner, tournamentId, ratings);
        var preview = draws.get(owner, tournamentId);
        var draft = draws.confirmPots(owner, tournamentId, pots.getId());
        var unconfirmed = schedule.findConfirmed(tournamentId);
        var confirmed = draws.confirm(owner, tournamentId, draft.getId());
        var published = schedule.findConfirmed(tournamentId);

        assertThat(preview).usingRecursiveComparison().isEqualTo(pots);
        assertThat(draft.getPhase()).isEqualTo(DrawPhase.DRAFT);
        assertThat(unconfirmed).isEmpty();
        assertThat(published).hasValueSatisfying(result -> assertThat(result)
                .usingRecursiveComparison().isEqualTo(confirmed));
        assertThat(confirmed.getLayout().getGroups()).flatExtracting(group -> group)
                .containsExactlyInAnyOrderElementsOf(participants);
    }

    @Test
    void invalidates_the_draft_after_removing_and_readding_the_same_participant() {
        long owner = organizer("draw-stale-owner");
        final long tournamentId = tournament(owner, "CHAMPIONSHIP", null);
        long participant = participants(tournamentId, 2).getFirst();
        var draft = draws.start(owner, tournamentId, Map.of());

        removals.remove(owner, tournamentId, participant);
        teams.add(owner, tournamentId, participant);

        assertThatThrownBy(() -> draws.confirm(owner, tournamentId, draft.getId()))
                .isInstanceOf(DrawStateException.class).hasMessage("DRAW_STALE");
        var replacement = draws.start(owner, tournamentId, Map.of());
        assertThat(replacement.getId()).isNotEqualTo(draft.getId());
    }

    @Test
    void confirmed_draw_prevents_both_adding_and_removing_participants() {
        long owner = organizer("draw-frozen-owner");
        long tournamentId = tournament(owner, "CUP", null);
        var participants = participants(tournamentId, 3);
        long newTeam = team("Дополнительная команда");
        var draft = draws.start(owner, tournamentId, Map.of());
        draws.confirm(owner, tournamentId, draft.getId());

        assertThatThrownBy(() -> teams.add(owner, tournamentId, newTeam))
                .isInstanceOf(DrawStateException.class).hasMessage("DRAW_ALREADY_CONFIRMED");
        assertThatThrownBy(() -> removals.remove(owner, tournamentId, participants.getFirst()))
                .isInstanceOf(DrawStateException.class).hasMessage("DRAW_ALREADY_CONFIRMED");
        assertThat(teams.list(owner, tournamentId).getAvailableTeams()).isEmpty();
    }

    @Test
    void concurrent_confirmations_return_the_same_saved_draw() throws Exception {
        // Arrange
        long owner = organizer("draw-concurrent-owner");
        long tournamentId = tournament(owner, "CHAMPIONSHIP", null);
        participants(tournamentId, 2);
        var draft = draws.start(owner, tournamentId, Map.of());
        var ready = new CyclicBarrier(2);

        // Act
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                ready.await(5, TimeUnit.SECONDS);
                return draws.confirm(owner, tournamentId, draft.getId());
            });
            var second = executor.submit(() -> {
                ready.await(5, TimeUnit.SECONDS);
                return draws.confirm(owner, tournamentId, draft.getId());
            });
            var result = first.get(10, TimeUnit.SECONDS);
            var retry = second.get(10, TimeUnit.SECONDS);

            // Assert
            assertThat(retry).usingRecursiveComparison().isEqualTo(result);
            assertThat(jdbc.sql("SELECT count(*) FROM tournament_draws WHERE tournament_id = :tournament")
                    .param(TOURNAMENT_PARAM, tournamentId).query(Long.class).single()).isEqualTo(1);
        }
    }

    private long organizer(String name) {
        long userId = jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", name).query(Long.class).single();
        jdbc.sql("INSERT INTO organizers (user_id) VALUES (:userId)").param("userId", userId).update();
        return userId;
    }

    private long tournament(long owner, String format, Integer groups) {
        return jdbc.sql(
                """
                INSERT INTO tournaments (organizer_id, title, tournament_type,
                                         players_per_team, planned_team_count, groups_per_tournament)
                SELECT organizer_id, 'Кубок', :format, 7, 8, :groups FROM organizers WHERE user_id = :owner
                RETURNING tournament_id
                """).param("owner", owner).param("format", format)
                .param("groups", groups, Types.INTEGER).query(Long.class).single();
    }

    private List<Long> participants(long tournamentId, int count) {
        List<Long> result = new ArrayList<>();
        for (int index = 1; index <= count; index++) {
            long teamId = team("Команда " + index);
            jdbc.sql("INSERT INTO teams_tournaments (team_id, tournament_id) VALUES (:team, :tournament)")
                    .param("team", teamId).param(TOURNAMENT_PARAM, tournamentId).update();
            result.add(teamId);
        }
        return result;
    }

    private long team(String title) {
        return jdbc.sql("INSERT INTO teams (title) VALUES (:title) RETURNING team_id")
                .param("title", title).query(Long.class).single();
    }
}
