package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

/**
 * Команда в списке выбора участников турнира.
 */
public interface TeamSelectionRow {

    /**
     * Возвращает идентификатор команды.
     */
    long getTeamId();

    /**
     * Возвращает название команды.
     */
    String getTitle();

    /**
     * Возвращает признак участия.
     */
    boolean getParticipates();
}
