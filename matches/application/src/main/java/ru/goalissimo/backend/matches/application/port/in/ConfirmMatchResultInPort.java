package ru.goalissimo.backend.matches.application.port.in;

import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.domain.model.MatchOutcome;

/** Фиксирует счёт и исход опубликованного матча. */
@FunctionalInterface
public interface ConfirmMatchResultInPort {

    /** Подтверждает или исправляет результат завершившегося матча. */
    void confirm(
            long matchId, MatchEditor editor, int firstTeamScore, int secondTeamScore,
            MatchOutcome outcome
    );
}
