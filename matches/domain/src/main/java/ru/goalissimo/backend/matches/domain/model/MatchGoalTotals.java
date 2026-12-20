package ru.goalissimo.backend.matches.domain.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;

/**
 * Голы матча с учётом команды, в пользу которой засчитано событие.
 */
@Getter
@EqualsAndHashCode
@ToString
@RequiredArgsConstructor
public final class MatchGoalTotals {

    /**
     * Голы в пользу первой команды.
     */
    private final long firstTeamGoals;

    /**
     * Голы в пользу второй команды.
     */
    private final long secondTeamGoals;

    /**
     * Голы, для которых нельзя однозначно определить команду.
     */
    private final long unresolvedGoals;
}
