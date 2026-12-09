package ru.goalissimo.backend.tournaments.application.dto;

/**
 * Этап подготовки жеребьёвки.
 */
public enum DrawPhase {

    /**
     * Корзины готовы к просмотру и подтверждению.
     */
    POTS_READY,

    /**
     * Распределение готово к просмотру и подтверждению.
     */
    DRAFT,

    /**
     * Результат доступен для составления расписания.
     */
    CONFIRMED
}
