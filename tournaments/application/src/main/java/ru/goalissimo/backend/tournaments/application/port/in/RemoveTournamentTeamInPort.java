package ru.goalissimo.backend.tournaments.application.port.in;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotParticipatingException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentAlreadyStartedException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;

/**
 * Входной порт подтверждённого удаления команды из состава турнира.
 */
@FunctionalInterface
public interface RemoveTournamentTeamInPort {

    /**
     * Удаляет участие выбранной команды до начала турнира.
     * Блокировка турнира, удаление связи и чтение состава выполняются в одной транзакции.
     * При ошибке удаления или чтения результата транзакция откатывается.
     *
     * @param userId идентификатор авторизованного пользователя
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор исключаемой команды
     * @return обновлённый состав, пустой список означает удаление последней команды
     * @throws OrganizerProfileNotFoundException если у пользователя нет профиля организатора
     * @throws TournamentNotFoundException если турнир отсутствует
     * @throws TournamentOrganizerMismatchException если профиль не относится к организатору турнира
     * @throws TournamentAlreadyStartedException если дата начала турнира наступила
     * @throws DrawStateException если жеребьёвка уже утверждена
     * @throws TournamentTeamNotParticipatingException если в составе нет указанной команды
     */
    List<TournamentTeam> remove(long userId, long tournamentId, long teamId);
}
