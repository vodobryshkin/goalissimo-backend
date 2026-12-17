package ru.goalissimo.backend.matches.application.dto;

import ru.goalissimo.backend.matches.domain.model.Match;

/**
 * Матч и названия для отображения в списке ближайших матчей.
 *
 * @param match данные матча
 * @param tournamentTitle название турнира
 * @param firstTeamTitle название первой команды
 * @param secondTeamTitle название второй команды
 * @param stadiumTitle название стадиона
 */
public record UpcomingMatch(
        Match match, String tournamentTitle, String firstTeamTitle, String secondTeamTitle,
        String stadiumTitle
) {
}
