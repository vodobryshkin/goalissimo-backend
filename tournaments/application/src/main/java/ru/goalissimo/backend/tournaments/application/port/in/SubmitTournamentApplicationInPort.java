package ru.goalissimo.backend.tournaments.application.port.in;

import ru.goalissimo.backend.tournaments.application.dto.TournamentApplicationResult;
import ru.goalissimo.backend.tournaments.application.exception.TournamentApplicationForbiddenException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;

/**
 * Входной порт подачи заявки команды на участие в турнире.
 */
@FunctionalInterface
public interface SubmitTournamentApplicationInPort {

    /**
     * Регистрирует заявку тренера от имени команды. Состав участников турнира не меняется.
     *
     * @param userId идентификатор авторизованного пользователя
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return зарегистрированная заявка, включая ранее сохранённую для той же пары
     * @throws TournamentNotFoundException если турнир отсутствует
     * @throws TournamentApplicationForbiddenException если связь тренера с командой не подтверждена
     */
    TournamentApplicationResult submit(long userId, long tournamentId, long teamId);
}
