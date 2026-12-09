package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentRosterOutPort;

/**
 * Хранит утверждённые составы команд в PostgreSQL.
 */
@Repository
public class TournamentRosterJdbcAdapter implements TournamentRosterOutPort {

    private static final String TOURNAMENT = "tournament";
    private static final String TEAM = "team";

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер утверждённых составов.
     *
     * @param jdbc клиент SQL-запросов
     */
    public TournamentRosterJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Возвращает необходимое число игроков и удерживает связь команды с турниром.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return необходимое число футболистов или пустой результат без участия команды
     */
    @Override
    public Optional<Integer> playersPerTeam(long tournamentId, long teamId) {
        return jdbc.sql(
                """
                SELECT t.players_per_team FROM teams_tournaments tt
                JOIN tournaments t USING (tournament_id)
                WHERE tt.tournament_id = :tournament AND tt.team_id = :team
                FOR KEY SHARE OF tt
                """).param(TOURNAMENT, tournamentId).param(TEAM, teamId)
                .query(Integer.class).optional();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> confirmedPlayers(long tournamentId, long teamId) {
        return jdbc.sql(
                """
                SELECT player_id FROM tournament_team_roster_players
                WHERE tournament_id = :tournament AND team_id = :team
                ORDER BY player_id
                """).param(TOURNAMENT, tournamentId).param(TEAM, teamId).query(Long.class).list();
    }

    /**
     * Копирует всех футболистов удерживаемого блокировкой состава одним запросом.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return сохранённые идентификаторы футболистов по возрастанию
     */
    @Override
    public List<Long> save(long tournamentId, long teamId) {
        return jdbc.sql(
                """
                WITH saved AS (
                    INSERT INTO tournament_team_roster_players (tournament_id, team_id, player_id)
                    SELECT :tournament, team_id, player_id FROM teams_players WHERE team_id = :team
                    RETURNING player_id
                )
                SELECT player_id FROM saved ORDER BY player_id
                """).param(TOURNAMENT, tournamentId).param(TEAM, teamId).query(Long.class).list();
    }
}
