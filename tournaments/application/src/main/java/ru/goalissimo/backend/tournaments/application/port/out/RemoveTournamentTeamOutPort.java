package ru.goalissimo.backend.tournaments.application.port.out;

/**
 * Исходящий порт удаления связи команды с выбранным турниром.
 */
@FunctionalInterface
public interface RemoveTournamentTeamOutPort {

    /**
     * Удаляет участие команды только в указанном турнире.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return true, если связь удалена, или false, если команда не участвовала в турнире
     */
    boolean removeParticipant(long tournamentId, long teamId);
}
