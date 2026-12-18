package ru.goalissimo.backend.matches.domain.model;

/**
 * Голы матча с учётом команды, в пользу которой засчитано событие.
 *
 * @param firstTeamGoals голы в пользу первой команды
 * @param secondTeamGoals голы в пользу второй команды
 * @param unresolvedGoals голы, для которых нельзя однозначно определить команду
 */
public record MatchGoalTotals(long firstTeamGoals, long secondTeamGoals, long unresolvedGoals) {
}
