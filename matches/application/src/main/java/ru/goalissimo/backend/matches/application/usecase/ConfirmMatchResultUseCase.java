package ru.goalissimo.backend.matches.application.usecase;

import java.time.Clock;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.exception.MatchResultException;
import ru.goalissimo.backend.matches.application.exception.MatchResultException.Reason;
import ru.goalissimo.backend.matches.application.port.in.ConfirmMatchResultInPort;
import ru.goalissimo.backend.matches.application.port.out.MatchResultOutPort;
import ru.goalissimo.backend.matches.domain.model.MatchOutcome;

/**
 * Фиксирует итоговый счёт и исход после проверки времени матча, доступа и голов.
 */
public final class ConfirmMatchResultUseCase implements ConfirmMatchResultInPort {

    private final MatchResultOutPort results;
    private final Clock clock;

    /**
     * Создаёт сценарий подтверждения результата.
     */
    public ConfirmMatchResultUseCase(MatchResultOutPort results, Clock clock) {
        this.results = results;
        this.clock = clock;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void confirm(
            long matchId, MatchEditor editor, int firstTeamScore, int secondTeamScore,
            MatchOutcome outcome
    ) {
        if (!editor.isOrganizer() && !editor.isReferee()) {
            throw new MatchResultException(Reason.MATCH_RESULT_FORBIDDEN);
        }
        if (firstTeamScore < 0 || secondTeamScore < 0) {
            throw new MatchResultException(Reason.INVALID_MATCH_SCORE);
        }
        results.inWriteTransaction(() -> {
            var end = results.lockMatchEnd(matchId)
                    .orElseThrow(() -> new MatchResultException(Reason.MATCH_NOT_FOUND));
            if (!results.canEdit(matchId, editor)) {
                throw new MatchResultException(Reason.MATCH_RESULT_FORBIDDEN);
            }
            var now = clock.instant();
            if (now.isBefore(end)) {
                throw new MatchResultException(Reason.MATCH_NOT_ENDED);
            }
            validateResult(matchId, firstTeamScore, secondTeamScore, outcome);
            results.confirm(matchId, firstTeamScore, secondTeamScore, outcome, now);
        });
    }

    private void validateResult(
            long matchId, int firstTeamScore, int secondTeamScore, MatchOutcome outcome
    ) {
        if (outcome == null || !outcome.matchesScore(firstTeamScore, secondTeamScore)) {
            throw new MatchResultException(Reason.MATCH_SCORE_OUTCOME_MISMATCH);
        }
        var goals = results.countGoals(matchId);
        if (goals.getUnresolvedGoals() > 0) {
            throw new MatchResultException(Reason.MATCH_GOAL_TEAM_UNRESOLVED);
        }
        if (goals.getFirstTeamGoals() != firstTeamScore
                || goals.getSecondTeamGoals() != secondTeamScore) {
            throw new MatchResultException(Reason.MATCH_RESULT_SCORE_MISMATCH);
        }
    }
}
