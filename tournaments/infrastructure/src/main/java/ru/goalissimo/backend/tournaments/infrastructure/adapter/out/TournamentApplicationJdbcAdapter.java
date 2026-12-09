package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.port.out.SubmitTournamentApplicationOutPort;

/**
 * Проверяет право подачи заявки и сохраняет её в PostgreSQL.
 */
@Repository
public class TournamentApplicationJdbcAdapter implements SubmitTournamentApplicationOutPort {

    private static final String TOURNAMENT_ID = "tournamentId";
    private static final String TEAM_ID = "teamId";

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер хранения заявок на участие в турнире.
     *
     * @param jdbc клиент SQL-запросов
     */
    public TournamentApplicationJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean tournamentExists(long tournamentId) {
        // Блокировка удерживает проверенный турнир до окончания подачи заявки.
        return jdbc.sql(
                """
                SELECT tournament_id FROM tournaments
                WHERE tournament_id = :tournamentId FOR KEY SHARE
                """).param(TOURNAMENT_ID, tournamentId).query(Long.class).optional().isPresent();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isCoachOfTeam(long userId, long teamId) {
        // Блокировка сохраняет подтверждённую связь тренера с командой до записи заявки.
        return jdbc.sql(
                """
                SELECT tc.team_id FROM teams_coaches tc JOIN coaches c ON c.coach_id = tc.coach_id
                WHERE c.user_id = :userId AND tc.team_id = :teamId
                FOR SHARE OF c, tc
                """).param("userId", userId).param(TEAM_ID, teamId)
                .query(Long.class).optional().isPresent();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long saveIfAbsent(long tournamentId, long teamId) {
        var inserted = jdbc.sql(
                """
                INSERT INTO tournament_team_applications (tournament_id, team_id)
                VALUES (:tournamentId, :teamId)
                ON CONFLICT (tournament_id, team_id) DO NOTHING
                RETURNING application_id
                """).param(TOURNAMENT_ID, tournamentId).param(TEAM_ID, teamId)
                .query(Long.class).optional();

        // Отдельный запрос видит фиксацию параллельной вставки после конфликта уникальности.
        return inserted.orElseGet(() -> existingId(tournamentId, teamId));
    }

    private long existingId(long tournamentId, long teamId) {
        return jdbc.sql(
                """
                SELECT application_id FROM tournament_team_applications
                WHERE tournament_id = :tournamentId AND team_id = :teamId
                """).param(TOURNAMENT_ID, tournamentId).param(TEAM_ID, teamId)
                .query(Long.class).single();
    }
}
