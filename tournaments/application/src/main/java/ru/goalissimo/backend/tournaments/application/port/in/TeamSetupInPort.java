package ru.goalissimo.backend.tournaments.application.port.in;

import ru.goalissimo.backend.tournaments.application.dto.CreateTeamCommand;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;

/**
 * Входной порт подготовки команд организатором.
 */
public interface TeamSetupInPort {

    /**
     * Создаёт команду.
     *
     * @param userId учётная запись организатора
     * @param command сведения о команде
     * @return сохранённая команда
     * @throws OrganizerProfileNotFoundException если у пользователя нет профиля организатора
     */
    TeamDetails create(long userId, CreateTeamCommand command);

    /**
     * Подтверждает связь команды с тренером. Повтор сохраняет ту же связь.
     *
     * @param userId учётная запись организатора
     * @param teamId идентификатор команды
     * @param coachUserId учётная запись тренера
     * @throws OrganizerProfileNotFoundException если у пользователя нет профиля организатора
     * @throws TeamManagementException если команды или профиля тренера нет
     */
    void confirmCoach(long userId, long teamId, long coachUserId);
}
