package ru.goalissimo.backend.tournaments.application.port.out;

/**
 * Исходящий порт проверок и сохранения заявок на участие в турнире.
 */
public interface SubmitTournamentApplicationOutPort {

    /**
     * Проверяет существование выбранного турнира.
     *
     * @param tournamentId идентификатор турнира
     * @return true, если турнир существует
     */
    boolean tournamentExists(long tournamentId);

    /**
     * Проверяет подтверждённую связь тренера с командой.
     *
     * @param userId идентификатор пользователя
     * @param teamId идентификатор команды
     * @return true, если пользователь указан тренером команды
     */
    boolean isCoachOfTeam(long userId, long teamId);

    /**
     * Сохраняет заявку для пары «турнир, команда». Операция не меняет состав участников.
     * Повторные и одновременные вызовы для одной пары возвращают идентификатор одной заявки.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return идентификатор сохранённой заявки
     */
    long saveIfAbsent(long tournamentId, long teamId);
}
