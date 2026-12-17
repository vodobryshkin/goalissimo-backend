package ru.goalissimo.backend.matches.application.port.in;

import ru.goalissimo.backend.matches.application.dto.MatchEditor;

/** Фиксирует итоговый счёт опубликованного матча. */
@FunctionalInterface
public interface ConfirmMatchResultInPort {

    /** Подтверждает или исправляет счёт завершившегося матча. */
    void confirm(long matchId, MatchEditor editor, int firstTeamScore, int secondTeamScore);
}
