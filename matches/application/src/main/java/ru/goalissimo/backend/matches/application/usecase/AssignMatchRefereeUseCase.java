package ru.goalissimo.backend.matches.application.usecase;

import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.exception.MatchRefereeException;
import ru.goalissimo.backend.matches.application.exception.MatchRefereeException.Reason;
import ru.goalissimo.backend.matches.application.port.in.AssignMatchRefereeInPort;
import ru.goalissimo.backend.matches.application.port.out.MatchRefereeOutPort;

/**
 * Проверяет полномочия организатора и назначаемого судьи.
 */
public final class AssignMatchRefereeUseCase implements AssignMatchRefereeInPort {

    private final MatchRefereeOutPort store;

    /**
     * Создаёт сценарий назначения.
     *
     * @param store хранилище назначений
     */
    public AssignMatchRefereeUseCase(MatchRefereeOutPort store) {
        this.store = store;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void assign(long matchId, MatchEditor editor, int refereeId) {
        if (!editor.isOrganizer()) {
            throw new MatchRefereeException(Reason.MATCH_REFEREE_FORBIDDEN);
        }
        store.inWriteTransaction(() -> {
            long owner = store.lockMatchOwner(matchId)
                    .orElseThrow(() -> new MatchRefereeException(Reason.MATCH_NOT_FOUND));
            if (owner != editor.getUserId()) {
                throw new MatchRefereeException(Reason.MATCH_REFEREE_FORBIDDEN);
            }
            boolean eligible = store.findRefereeRole(refereeId)
                    .orElseThrow(() -> new MatchRefereeException(Reason.REFEREE_NOT_FOUND));
            if (!eligible) {
                throw new MatchRefereeException(Reason.REFEREE_ROLE_REQUIRED);
            }
            store.assign(matchId, refereeId);
        });
    }
}
