package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.DrawPhase;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentDrawOutPort;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.DrawDocument;
import tools.jackson.databind.ObjectMapper;

/**
 * Хранит состояние жеребьёвки и связанные с ним корзины в PostgreSQL.
 */
@Repository
public class TournamentDrawJdbcAdapter implements TournamentDrawOutPort {

    private static final String TOURNAMENT_PARAM = "tournament";
    private static final String REVISION_COLUMN = "roster_revision";
    private static final String PHASE = "phase";
    private static final String PAYLOAD = "payload";

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    /**
     * Создаёт адаптер хранения жеребьёвки.
     *
     * @param jdbc клиент запросов к PostgreSQL
     * @param json преобразование снимков в JSON
     */
    public TournamentDrawJdbcAdapter(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long rosterRevision(long tournamentId) {
        return jdbc.sql("SELECT roster_revision FROM tournaments WHERE tournament_id = :tournament")
                .param(TOURNAMENT_PARAM, tournamentId).query(Long.class).single();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<DrawSnapshot> find(long tournamentId) {
        return jdbc.sql(
                """
                SELECT draw_id, tournament_id, roster_revision, phase, payload
                FROM tournament_draws WHERE tournament_id = :tournament
                """).param(TOURNAMENT_PARAM, tournamentId).query((row, index) -> {
                    var doc = json.readValue(row.getString(PAYLOAD), DrawDocument.class);
                    return new DrawSnapshot(row.getLong("draw_id"), row.getLong("tournament_id"),
                            row.getLong(REVISION_COLUMN), DrawPhase.valueOf(row.getString(PHASE)),
                            doc.getPots(), layout(doc));
                }).optional();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long replace(
            long tournamentId, long rosterRevision, DrawPhase phase,
            List<List<Long>> pots, DrawLayout layout
    ) {
        return jdbc.sql(
                """
                INSERT INTO tournament_draws (tournament_id, roster_revision, phase, payload)
                VALUES (:tournament, :revision, :phase, CAST(:payload AS jsonb))
                ON CONFLICT (tournament_id) DO UPDATE
                SET draw_id = EXCLUDED.draw_id, roster_revision = EXCLUDED.roster_revision,
                    phase = EXCLUDED.phase, payload = EXCLUDED.payload
                RETURNING draw_id
                """).param(TOURNAMENT_PARAM, tournamentId).param("revision", rosterRevision)
                .param(PHASE, phase.name()).param(PAYLOAD, serialize(pots, layout))
                .query(Long.class).single();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void update(DrawSnapshot snapshot) {
        jdbc.sql(
                """
                UPDATE tournament_draws SET phase = :phase, payload = CAST(:payload AS jsonb)
                WHERE draw_id = :draw
                """).param("draw", snapshot.getId()).param(PHASE, snapshot.getPhase().name())
                .param(PAYLOAD, serialize(snapshot.getPots(), snapshot.getLayout())).update();
    }

    private String serialize(List<List<Long>> pots, DrawLayout layout) {
        var doc = new DrawDocument();
        doc.setPots(pots);
        if (layout != null) {
            doc.setFormat(layout.getFormat());
            doc.setSeedOrder(layout.getSeedOrder());
            doc.setCupSlots(layout.getCupSlots());
            doc.setGroups(layout.getGroups());
        }
        return json.writeValueAsString(doc);
    }

    private static DrawLayout layout(DrawDocument doc) {
        if (doc.getFormat() == null) {
            return null;
        }
        return new DrawLayout(
                doc.getFormat(), doc.getSeedOrder(), doc.getCupSlots(), doc.getGroups());
    }
}
