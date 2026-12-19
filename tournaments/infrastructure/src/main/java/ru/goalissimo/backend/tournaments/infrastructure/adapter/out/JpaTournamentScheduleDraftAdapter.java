package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.ScheduleDraft;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleDraftOutPort;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.DraftMatchEntity;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.ScheduleDraftEntity;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.mapper.ScheduleMapper;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.DraftMatchRepository;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.ScheduleRepository;

/**
 * Хранит черновые матчи в отдельных таблицах до публикации расписания.
 */
@Repository
public class JpaTournamentScheduleDraftAdapter implements TournamentScheduleDraftOutPort {

    private final ScheduleRepository drafts;
    private final DraftMatchRepository draftMatches;

    /**
     * Создаёт адаптер.
     */
    public JpaTournamentScheduleDraftAdapter(
            ScheduleRepository drafts, DraftMatchRepository draftMatches
    ) {
        this.drafts = drafts;
        this.draftMatches = draftMatches;
    }

    @Override
    public Optional<ScheduleDraft> find(long tournamentId) {
        return drafts.findByTournamentId(tournamentId).map(draft -> new ScheduleDraft(
                draft.getId(), drafts.findDraftMatches(draft.getId()).stream()
                        .map(ScheduleMapper::match).toList()));
    }

    @Override
    public void replace(long tournamentId, List<MatchPlacement> matches) {
        drafts.deleteDraft(tournamentId);
        long draftId = drafts.save(ScheduleDraftEntity.forTournament(tournamentId)).getId();
        for (MatchPlacement match : matches) {
            draftMatches.save(DraftMatchEntity.forPlacement(draftId, tournamentId, match));
        }
    }

    @Override
    public void move(long draftId, long matchId, MatchPlacement placement) {
        draftMatches.move(draftId, matchId, placement.getStadiumId(),
                placement.getStart(), placement.getEnd());
    }

    @Override
    public void remove(long draftId) {
        drafts.deleteById(draftId);
    }
}
