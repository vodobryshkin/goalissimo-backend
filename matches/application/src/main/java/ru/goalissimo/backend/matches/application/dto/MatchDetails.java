package ru.goalissimo.backend.matches.application.dto;

import lombok.Data;
import ru.goalissimo.backend.matches.domain.model.Match;
import ru.goalissimo.backend.matches.domain.model.MatchScore;

/**
 * Данные для карточки опубликованного матча.
 */
@Data
public final class MatchDetails {

    /**
     * Данные матча.
     */
    private final Match match;

    /**
     * Название турнира.
     */
    private final String tournamentTitle;

    /**
     * Название первой команды.
     */
    private final String firstTeamTitle;

    /**
     * Название второй команды.
     */
    private final String secondTeamTitle;

    /**
     * Название стадиона.
     */
    private final String stadiumTitle;

    /**
     * Подтверждённый счёт или null.
     */
    private final MatchScore score;
}
