package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.ScheduleDraft;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleDraftOutPort;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;

/**
 * Хранит черновые матчи в отдельных таблицах до публикации расписания.
 */
@Repository
public class TournamentScheduleDraftJdbcAdapter implements TournamentScheduleDraftOutPort {

    private static final String DRAFT = "draft";
    private static final String TOURNAMENT = "tournament";

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер хранения черновика.
     *
     * @param jdbc клиент PostgreSQL
     */
    public TournamentScheduleDraftJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<ScheduleDraft> find(long tournamentId) {
        return jdbc.sql(
                """
                SELECT draft_id FROM tournament_schedule_drafts WHERE tournament_id = :tournament
                """).param(TOURNAMENT, tournamentId)
                .query(Long.class).optional()
                .map(id -> new ScheduleDraft(id, findMatches(id)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void replace(long tournamentId, List<MatchPlacement> matches) {
        jdbc.sql("DELETE FROM tournament_schedule_drafts WHERE tournament_id = :tournament")
                .param(TOURNAMENT, tournamentId).update();
        long draftId = jdbc.sql(
                """
                INSERT INTO tournament_schedule_drafts (tournament_id) VALUES (:tournament)
                RETURNING draft_id
                """).param(TOURNAMENT, tournamentId).query(Long.class).single();
        for (MatchPlacement match : matches) {
            bindPlacement(jdbc.sql(
                    """
                    INSERT INTO tournament_schedule_draft_matches (
                        draft_id, tournament_id, first_team_id, second_team_id,
                        stadium_id, start_time, end_time
                    ) VALUES (:draft, :tournament, :first, :second, :stadium, :start, :end)
                    """), match)
                    .param(DRAFT, draftId)
                    .param(TOURNAMENT, tournamentId)
                    .param("first", match.getPair().getFirstTeamId())
                    .param("second", match.getPair().getSecondTeamId())
                    .update();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void move(long draftId, long matchId, MatchPlacement placement) {
        bindPlacement(jdbc.sql(
                """
                UPDATE tournament_schedule_draft_matches SET stadium_id = :stadium,
                    start_time = :start, end_time = :end
                WHERE draft_id = :draft AND match_id = :match
                """), placement).param(DRAFT, draftId).param("match", matchId).update();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void remove(long draftId) {
        jdbc.sql("DELETE FROM tournament_schedule_drafts WHERE draft_id = :draft")
                .param(DRAFT, draftId).update();
    }

    private List<ScheduledMatch> findMatches(long draftId) {
        return jdbc.sql(TournamentScheduleJdbcAdapter.MATCH_DETAILS
                .formatted("tournament_schedule_draft_matches")
                + " WHERE m.draft_id = :draft ORDER BY m.start_time, m.match_id")
                .param(DRAFT, draftId)
                .query((rows, index) -> TournamentScheduleJdbcAdapter.readMatch(rows))
                .list();
    }

    private static JdbcClient.StatementSpec bindPlacement(
            JdbcClient.StatementSpec statement, MatchPlacement placement
    ) {
        return statement.param("stadium", placement.getStadiumId())
                .param("start", placement.getStart().atOffset(ZoneOffset.UTC))
                .param("end", placement.getEnd().atOffset(ZoneOffset.UTC));
    }
}
