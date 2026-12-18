package ru.goalissimo.backend.matches.domain.model;

/**
 * Подтверждённый итоговый счёт матча.
 *
 * @param firstTeamScore счёт первой команды
 * @param secondTeamScore счёт второй команды
 */
public record MatchScore(int firstTeamScore, int secondTeamScore) {
}
