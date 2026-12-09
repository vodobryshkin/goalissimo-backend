package ru.goalissimo.backend.tournaments.application.port.in;

import ru.goalissimo.backend.tournaments.application.dto.TournamentRosterResult;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;

/**
 * Входной порт утверждения состава команды для турнира.
 */
@FunctionalInterface
public interface ConfirmTournamentRosterInPort {

    /**
     * Сохраняет снимок состава команды. Повтор возвращает уже сохранённый список.
     *
     * @param userId учётная запись тренера
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return сохранённый состав команды для турнира
     * @throws TeamManagementException если тренер не связан с командой, команда отсутствует,
     *         не состоит в турнире или в составе недостаточно футболистов
     */
    TournamentRosterResult confirm(long userId, long tournamentId, long teamId);
}
