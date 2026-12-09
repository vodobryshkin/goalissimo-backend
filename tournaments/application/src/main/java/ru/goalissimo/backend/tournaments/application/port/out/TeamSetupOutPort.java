package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.Optional;
import ru.goalissimo.backend.tournaments.application.dto.CreateTeamCommand;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;

/**
 * Исходящий порт создания команд и назначения тренеров.
 */
public interface TeamSetupOutPort {

    /**
     * Сохраняет новую команду.
     *
     * @param command сведения о команде
     * @return сохранённая команда
     */
    TeamDetails create(CreateTeamCommand command);

    /**
     * Проверяет существование команды.
     *
     * @param teamId идентификатор команды
     * @return признак существования команды
     */
    boolean teamExists(long teamId);

    /**
     * Возвращает профиль тренера пользователя.
     *
     * @param userId идентификатор пользователя
     * @return идентификатор тренера или пустой результат при отсутствии профиля
     */
    Optional<Long> findCoachId(long userId);

    /**
     * Сохраняет связь тренера с командой и убирает соответствующий ожидающий запрос.
     *
     * @param teamId идентификатор команды
     * @param coachId идентификатор профиля тренера
     */
    void confirmCoach(long teamId, long coachId);
}
