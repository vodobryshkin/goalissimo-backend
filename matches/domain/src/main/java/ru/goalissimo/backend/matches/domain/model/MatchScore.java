package ru.goalissimo.backend.matches.domain.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;

/**
 * Подтверждённый итоговый счёт матча.
 */
@Getter
@EqualsAndHashCode
@ToString
@RequiredArgsConstructor
public final class MatchScore {

    /**
     * Счёт первой команды.
     */
    private final int firstTeamScore;

    /**
     * Счёт второй команды.
     */
    private final int secondTeamScore;
}
