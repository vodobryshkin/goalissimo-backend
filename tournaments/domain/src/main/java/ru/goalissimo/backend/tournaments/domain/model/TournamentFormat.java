package ru.goalissimo.backend.tournaments.domain.model;

/**
 * Формат проведения футбольного турнира.
 */
public enum TournamentFormat {

    /**
     * Чемпионат.
     */
    CHAMPIONSHIP,

    /**
     * Кубок без группового этапа.
     */
    CUP,

    /**
     * Кубок с групповым этапом.
     */
    CUP_WITH_GROUP_STAGE
}
