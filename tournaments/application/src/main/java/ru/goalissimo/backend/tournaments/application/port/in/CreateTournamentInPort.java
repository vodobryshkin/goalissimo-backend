package ru.goalissimo.backend.tournaments.application.port.in;

import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentCommand;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentResult;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;

/**
 * Входной порт создания футбольного турнира.
 */
@FunctionalInterface
public interface CreateTournamentInPort {

    /**
     * Создаёт и сохраняет турнир для профиля организатора текущего пользователя.
     *
     * @param userId идентификатор авторизованного пользователя
     * @param command параметры нового турнира
     * @return идентификатор и параметры сохранённого турнира
     * @throws OrganizerProfileNotFoundException если у пользователя нет профиля организатора
     * @throws IllegalArgumentException если параметры турнира недопустимы
     */
    CreateTournamentResult create(long userId, CreateTournamentCommand command);
}
