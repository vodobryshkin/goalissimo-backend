package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleOutPort;
import ru.goalissimo.backend.tournaments.domain.model.MatchPair;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;

/**
 * Сохраняет расписание и блокирует общие ресурсы на время его генерации.
 */
@Repository
public class TournamentScheduleJdbcAdapter implements TournamentScheduleOutPort {

    static final String MATCH_DETAILS =
            """
            SELECT m.match_id, m.first_team_id, m.second_team_id,
                   m.stadium_id, m.start_time, m.end_time, s.title, s.city, s.address, s.capacity,
                   a.title AS first_team_title, b.title AS second_team_title
            FROM %s m JOIN stadiums s ON s.stadium_id = m.stadium_id
            JOIN teams a ON a.team_id = m.first_team_id
            JOIN teams b ON b.team_id = m.second_team_id
            """;

    private static final String TOURNAMENT = "tournament";
    private static final String BIGINT = "bigint";

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер хранения расписания.
     *
     * @param jdbc клиент PostgreSQL
     */
    public TournamentScheduleJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void lockResources(List<Long> teamIds, List<Long> stadiumIds) {
        // Единый порядок блокировок для всех турниров. Проверки внешних ключей могут
        // выполняться параллельно, пока генерация держит блокировки FOR NO KEY UPDATE.
        jdbc.sql(
                """
                SELECT team_id FROM teams
                WHERE team_id = ANY(:ids) ORDER BY team_id FOR NO KEY UPDATE
                """).param("ids", new SqlArrayValue(BIGINT, teamIds.toArray()))
                .query(Long.class).list();
        jdbc.sql(
                """
                SELECT stadium_id FROM stadiums
                WHERE stadium_id = ANY(:ids) ORDER BY stadium_id FOR NO KEY UPDATE
                """).param("ids", new SqlArrayValue(BIGINT, stadiumIds.toArray()))
                .query(Long.class).list();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MatchPlacement> findOccupied(
            long tournamentId, List<Long> teamIds, List<Long> stadiumIds
    ) {
        return jdbc.sql(
                """
                SELECT first_team_id, second_team_id, stadium_id, start_time, end_time
                FROM matches WHERE tournament_id <> :tournament
                    AND (stadium_id = ANY(:stadiums)
                         OR first_team_id = ANY(:teams) OR second_team_id = ANY(:teams))
                """).param(TOURNAMENT, tournamentId)
                .param("teams", new SqlArrayValue(BIGINT, teamIds.toArray()))
                .param("stadiums", new SqlArrayValue(BIGINT, stadiumIds.toArray()))
                .query((rows, index) -> placement(rows)).list();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(long tournamentId, List<MatchPlacement> matches) {
        for (MatchPlacement match : matches) {
            jdbc.sql(
                    """
                    INSERT INTO matches (
                        tournament_id, first_team_id, second_team_id, stadium_id, start_time, end_time
                    ) VALUES (:tournament, :firstTeam, :secondTeam, :stadium, :start, :end)
                    ON CONFLICT (tournament_id, first_team_id, second_team_id) DO UPDATE
                    SET stadium_id = EXCLUDED.stadium_id, start_time = EXCLUDED.start_time,
                        end_time = EXCLUDED.end_time
                    WHERE (matches.stadium_id, matches.start_time, matches.end_time)
                        IS DISTINCT FROM (EXCLUDED.stadium_id, EXCLUDED.start_time, EXCLUDED.end_time)
                    """).param(TOURNAMENT, tournamentId)
                    .param("firstTeam", match.getPair().getFirstTeamId())
                    .param("secondTeam", match.getPair().getSecondTeamId())
                    .param("stadium", match.getStadiumId())
                    .param("start", match.getStart().atOffset(ZoneOffset.UTC))
                    .param("end", match.getEnd().atOffset(ZoneOffset.UTC))
                    .update();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ScheduledMatch> findAll(long tournamentId) {
        return jdbc.sql(MATCH_DETAILS.formatted("matches")
                + " WHERE m.tournament_id = :tournament ORDER BY m.start_time, m.match_id")
                .param(TOURNAMENT, tournamentId)
                .query((rows, index) -> readMatch(rows)).list();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isParticipant(long tournamentId, long userId) {
        return jdbc.sql(
                """
                SELECT EXISTS (
                    SELECT FROM teams_tournaments tt WHERE tt.tournament_id = :tournament
                        AND (EXISTS (
                            SELECT FROM teams_coaches tc JOIN coaches c ON c.coach_id = tc.coach_id
                            WHERE tc.team_id = tt.team_id AND c.user_id = :user
                        ) OR EXISTS (
                            SELECT FROM teams_players tp JOIN players p ON p.player_id = tp.player_id
                            WHERE tp.team_id = tt.team_id AND p.user_id = :user
                        ))
                )
                """).param(TOURNAMENT, tournamentId).param("user", userId)
                .query(Boolean.class).single();
    }

    static ScheduledMatch readMatch(ResultSet rows) throws SQLException {
        return new ScheduledMatch(rows.getLong("match_id"), placement(rows),
                rows.getString("first_team_title"), rows.getString("second_team_title"),
                new StadiumDetails(rows.getString("title"), rows.getString("city"),
                        rows.getString("address"), rows.getObject("capacity", Integer.class)));
    }

    private static MatchPlacement placement(ResultSet rows) throws SQLException {
        var pair = new MatchPair(rows.getLong("first_team_id"), rows.getLong("second_team_id"));
        return new MatchPlacement(pair, rows.getLong("stadium_id"),
                rows.getObject("start_time", OffsetDateTime.class).toInstant(),
                rows.getObject("end_time", OffsetDateTime.class).toInstant());
    }
}
