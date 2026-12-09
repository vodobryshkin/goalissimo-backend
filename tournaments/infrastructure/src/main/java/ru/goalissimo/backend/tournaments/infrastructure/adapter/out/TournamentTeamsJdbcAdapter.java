package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeamsResult;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.out.RemoveTournamentTeamOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/**
 * Читает турнир и сохраняет его состав в PostgreSQL.
 */
@Repository
public class TournamentTeamsJdbcAdapter
        implements TournamentTeamsOutPort, RemoveTournamentTeamOutPort {

    private static final String TOURNAMENT_ID = "tournamentId";
    private static final String TEAM_ID = "teamId";
    private static final String FIND_TOURNAMENT =
            """
            SELECT organizer_id, title, description, tournament_type, players_per_team,
                   planned_team_count, groups_per_tournament, start_date
            FROM tournaments WHERE tournament_id = :tournamentId
            """;

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер состава турнира.
     *
     * @param jdbc клиент SQL-запросов
     */
    public TournamentTeamsJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Tournament> findTournament(long tournamentId) {
        return readTournament(tournamentId, FIND_TOURNAMENT);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Tournament> findTournamentForUpdate(long tournamentId) {
        return readTournament(tournamentId, FIND_TOURNAMENT + " FOR UPDATE");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isDrawConfirmed(long tournamentId) {
        return jdbc.sql(
                """
                SELECT EXISTS (
                    SELECT 1 FROM tournament_draws
                    WHERE tournament_id = :tournamentId AND phase = 'CONFIRMED'
                )
                """).param(TOURNAMENT_ID, tournamentId).query(Boolean.class).single();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentTeamsResult findSelection(long tournamentId) {
        return jdbc.sql(
                """
                SELECT t.team_id, t.title, tt.team_id IS NOT NULL AS participates
                FROM teams t LEFT JOIN teams_tournaments tt
                    ON tt.team_id = t.team_id AND tt.tournament_id = :tournamentId
                ORDER BY t.team_id
                """).param(TOURNAMENT_ID, tournamentId).query(rows -> {
                    List<TournamentTeam> participants = new ArrayList<>();
                    List<TournamentTeam> available = new ArrayList<>();
                    while (rows.next()) {
                        var group = rows.getBoolean("participates") ? participants : available;
                        group.add(readTeam(rows));
                    }
                    return new TournamentTeamsResult(participants, available);
                });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TournamentTeam> findParticipants(long tournamentId) {
        return jdbc.sql(
                """
                SELECT t.team_id, t.title
                FROM teams_tournaments tt JOIN teams t ON t.team_id = tt.team_id
                WHERE tt.tournament_id = :tournamentId ORDER BY t.team_id
                """).param(TOURNAMENT_ID, tournamentId).query((row, index) -> readTeam(row)).list();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addParticipantIfAbsent(long tournamentId, long teamId) {
        // Проверяем наличие команды отдельно от результата вставки, чтобы принять повтор.
        boolean teamExists = jdbc.sql(
                """
                WITH target_team AS (
                    SELECT team_id FROM teams WHERE team_id = :teamId FOR KEY SHARE
                ),
                added AS (
                    INSERT INTO teams_tournaments (tournament_id, team_id)
                    SELECT :tournamentId, team_id FROM target_team
                    ON CONFLICT (tournament_id, team_id) DO NOTHING
                )
                SELECT EXISTS (SELECT 1 FROM target_team)
                """).param(TOURNAMENT_ID, tournamentId).param(TEAM_ID, teamId)
                .query(Boolean.class).single();
        if (!teamExists) {
            throw new TournamentTeamNotFoundException();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeParticipant(long tournamentId, long teamId) {
        return jdbc.sql(
                """
                DELETE FROM teams_tournaments
                WHERE tournament_id = :tournamentId AND team_id = :teamId
                """).param(TOURNAMENT_ID, tournamentId).param(TEAM_ID, teamId).update() == 1;
    }

    private Optional<Tournament> readTournament(long tournamentId, String sql) {
        return jdbc.sql(sql).param(TOURNAMENT_ID, tournamentId)
                .query((row, index) -> new Tournament(
                        row.getLong("organizer_id"), row.getString("title"),
                        row.getString("description"),
                        row.getInt("players_per_team"), row.getInt("planned_team_count"),
                        TournamentFormat.valueOf(row.getString("tournament_type")),
                        row.getObject("groups_per_tournament", Integer.class),
                        row.getObject("start_date", LocalDate.class)
                )).optional();
    }

    private static TournamentTeam readTeam(ResultSet row) throws SQLException {
        return new TournamentTeam(row.getLong("team_id"), row.getString("title"));
    }
}
