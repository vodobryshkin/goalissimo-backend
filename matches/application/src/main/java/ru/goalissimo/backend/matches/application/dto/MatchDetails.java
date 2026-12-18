package ru.goalissimo.backend.matches.application.dto;

import ru.goalissimo.backend.matches.domain.model.Match;
import ru.goalissimo.backend.matches.domain.model.MatchScore;

/**
 * Данные для карточки опубликованного матча.
 *
 * @param match данные матча
 * @param tournamentTitle название турнира
 * @param firstTeamTitle название первой команды
 * @param secondTeamTitle название второй команды
 * @param stadiumTitle название стадиона
 * @param score подтверждённый счёт или null
 */
public record MatchDetails(
        Match match, String tournamentTitle, String firstTeamTitle, String secondTeamTitle,
        String stadiumTitle, MatchScore score
) {
}
