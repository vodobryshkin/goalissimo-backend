package ru.goalissimo.backend.tournaments.application.port.out;

import ru.goalissimo.backend.tournaments.domain.model.Tournament;

/**
 * Исходящий порт сохранения нового турнира.
 */
@FunctionalInterface
public interface SaveTournamentOutPort {

    /**
     * Сохраняет новый турнир и его связь с организатором.
     *
     * @param tournament проверенные данные нового турнира
     * @return идентификатор созданного турнира
     */
    long save(Tournament tournament);
}
