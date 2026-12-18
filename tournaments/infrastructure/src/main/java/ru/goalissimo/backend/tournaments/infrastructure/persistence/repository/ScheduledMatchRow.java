package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

/**
 * Матч с названиями команд и реквизитами площадки.
 */
public interface ScheduledMatchRow extends PlacementRow {

    /**
     * Возвращает идентификатор матча.
     */
    long getMatchId();

    /**
     * Возвращает название первой команды.
     */
    String getFirstTeamTitle();

    /**
     * Возвращает название второй команды.
     */
    String getSecondTeamTitle();

    /**
     * Возвращает название стадиона.
     */
    String getTitle();

    /**
     * Возвращает город.
     */
    String getCity();

    /**
     * Возвращает адрес.
     */
    String getAddress();

    /**
     * Возвращает вместимость стадиона.
     */
    Integer getCapacity();
}
