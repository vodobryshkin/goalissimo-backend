package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.dto.TeamPlayer;
import ru.goalissimo.backend.tournaments.application.port.out.TeamRosterOutPort;

/**
 * Хранит составы команд в PostgreSQL.
 */
@Repository
public class TeamRosterJdbcAdapter implements TeamRosterOutPort {

    private static final String TEAM = "team";
    private static final String PLAYER = "player";

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер составов.
     *
     * @param jdbc клиент SQL-запросов
     */
    public TeamRosterJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Возвращает команду, при изменении состава блокирует её строку.
     *
     * @param teamId идентификатор команды
     * @param forUpdate нужна ли блокировка строки
     * @return команда или пустой результат при её отсутствии
     */
    @Override
    public Optional<TeamDetails> findTeam(long teamId, boolean forUpdate) {
        return jdbc.sql(
                """
                SELECT team_id, title, description, logo_link FROM teams
                WHERE team_id = :team
                """ + (forUpdate ? " FOR NO KEY UPDATE" : "")).param(TEAM, teamId)
                .query((row, index) -> new TeamDetails(
                        row.getLong("team_id"), row.getString("title"),
                        row.getString("description"), row.getString("logo_link"))).optional();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isConfirmedCoach(long teamId, long userId) {
        return jdbc.sql(
                """
                SELECT EXISTS (
                    SELECT 1 FROM teams_coaches tc JOIN coaches c USING (coach_id)
                    WHERE tc.team_id = :team AND c.user_id = :user
                )
                """).param(TEAM, teamId).param("user", userId).query(Boolean.class).single();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TeamPlayer> findPlayers(long teamId, boolean assigned) {
        return jdbc.sql(
                """
                SELECT p.player_id, COALESCE(u.full_name, u.username) AS display_name
                FROM players p JOIN users u ON u.user_id = p.user_id
                WHERE EXISTS (
                    SELECT 1 FROM teams_players tp
                    WHERE tp.team_id = :team AND tp.player_id = p.player_id
                ) = :assigned
                ORDER BY p.player_id
                """).param(TEAM, teamId).param("assigned", assigned)
                .query((row, index) -> new TeamPlayer(
                        row.getLong("player_id"), row.getString("display_name")))
                .list();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean playerExists(long playerId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM players WHERE player_id = :player)")
                .param(PLAYER, playerId).query(Boolean.class).single();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addPlayer(long teamId, long playerId) {
        jdbc.sql(
                """
                INSERT INTO teams_players (team_id, player_id) VALUES (:team, :player)
                ON CONFLICT (team_id, player_id) DO NOTHING
                """).param(TEAM, teamId).param(PLAYER, playerId).update();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removePlayer(long teamId, long playerId) {
        jdbc.sql("DELETE FROM teams_players WHERE team_id = :team AND player_id = :player")
                .param(TEAM, teamId).param(PLAYER, playerId).update();
    }
}
