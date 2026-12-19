package ru.goalissimo.backend.matches.infrastructure.adapter.out;

import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.port.out.MatchResultOutPort;
import ru.goalissimo.backend.matches.domain.model.MatchGoalTotals;
import ru.goalissimo.backend.matches.domain.model.MatchOutcome;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEntity;
import ru.goalissimo.backend.matches.infrastructure.persistence.repository.MatchEventRepository;
import ru.goalissimo.backend.matches.infrastructure.persistence.repository.MatchRepository;

/**
 * Фиксирует подтверждённый результат в PostgreSQL.
 */
@Repository
public class JpaMatchResultAdapter implements MatchResultOutPort {

    private final MatchRepository matches;
    private final MatchEventRepository events;

    /**
     * Создаёт адаптер фиксации результата.
     */
    public JpaMatchResultAdapter(MatchRepository matches, MatchEventRepository events) {
        this.matches = matches;
        this.events = events;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void inWriteTransaction(Runnable operation) {
        operation.run();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Instant> lockMatchEnd(long matchId) {
        return matches.findForUpdate(matchId).map(MatchEntity::getEnd);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canEdit(long matchId, MatchEditor editor) {
        return matches.canEdit(
                matchId, editor.getUserId(), editor.isOrganizer(), editor.isReferee());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public MatchGoalTotals countGoals(long matchId) {
        var goals = events.countGoals(matchId);
        return new MatchGoalTotals(
                goals.getFirstTeamGoals(), goals.getSecondTeamGoals(), goals.getUnresolvedGoals());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void confirm(
            long matchId, int firstTeamScore, int secondTeamScore,
            MatchOutcome outcome, Instant confirmedAt
    ) {
        matches.confirmResult(
                matchId, firstTeamScore, secondTeamScore, outcome.name(), confirmedAt);
    }
}
