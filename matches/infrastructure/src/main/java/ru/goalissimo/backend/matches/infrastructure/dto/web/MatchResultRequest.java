package ru.goalissimo.backend.matches.infrastructure.dto.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Итоговый счёт матча.
 *
 * @param firstTeamScore число голов первой команды с учётом автоголов
 * @param secondTeamScore число голов второй команды с учётом автоголов
 */
public record MatchResultRequest(
        @NotNull @PositiveOrZero Integer firstTeamScore,
        @NotNull @PositiveOrZero Integer secondTeamScore
) {
}
