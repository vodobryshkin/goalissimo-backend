package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.DrawPhase;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentDrawOutPort;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.DrawDocument;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TournamentDrawRepository;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TournamentRepository;
import tools.jackson.databind.ObjectMapper;

/**
 * Хранит состояние жеребьёвки и связанные с ним корзины в PostgreSQL.
 */
@Repository
public class JpaTournamentDrawAdapter implements TournamentDrawOutPort {

    private final TournamentRepository tournaments;
    private final TournamentDrawRepository draws;
    private final ObjectMapper json;

    /**
     * Создаёт адаптер.
     */
    public JpaTournamentDrawAdapter(
            TournamentRepository tournaments, TournamentDrawRepository draws, ObjectMapper json
    ) {
        this.tournaments = tournaments;
        this.draws = draws;
        this.json = json;
    }

    @Override
    public long rosterRevision(long tournamentId) {
        return tournaments.rosterRevision(tournamentId);
    }

    @Override
    public Optional<DrawSnapshot> find(long tournamentId) {
        return draws.findByTournamentId(tournamentId).map(draw -> {
            var doc = json.readValue(draw.getPayload(), DrawDocument.class);
            return new DrawSnapshot(draw.getId(), draw.getTournamentId(), draw.getRosterRevision(),
                    draw.getPhase(), doc.getPots(), layout(doc));
        });
    }

    @Override
    public long replace(
            long tournamentId, long rosterRevision, DrawPhase phase,
            List<List<Long>> pots, DrawLayout layout
    ) {
        return draws.replace(tournamentId, rosterRevision, phase.name(), serialize(pots, layout));
    }

    @Override
    public void update(DrawSnapshot snapshot) {
        draws.updateSnapshot(snapshot.getId(), snapshot.getPhase().name(),
                serialize(snapshot.getPots(), snapshot.getLayout()));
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
