package ru.goalissimo.backend.tournaments.application.port.in;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeamsResult;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotFoundException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentAlreadyStartedException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;

/**
 * Входной порт просмотра и пополнения состава турнира.
 */
public interface TournamentTeamsInPort {

    /**
     * Возвращает состав турнира и команды для добавления его организатору.
     *
     * @param userId идентификатор авторизованного пользователя
     * @param tournamentId идентификатор турнира
     * @return текущий состав и доступные команды. После начала турнира или утверждения жеребьёвки
     *         список доступных команд пуст.
     * @throws OrganizerProfileNotFoundException если у пользователя нет профиля организатора
     * @throws TournamentNotFoundException если турнир отсутствует
     * @throws TournamentOrganizerMismatchException если текущий пользователь не организатор турнира
     */
    TournamentTeamsResult list(long userId, long tournamentId);

    /**
     * Добавляет команду в состав турнира до его начала.
     * Блокировка турнира и добавление выполняются в одной транзакции.
     * При ошибке сохранения или чтения результата транзакция откатывается.
     *
     * @param userId идентификатор авторизованного пользователя
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return текущий состав. При повторном добавлении состав не изменяется.
     * @throws OrganizerProfileNotFoundException если у пользователя нет профиля организатора
     * @throws TournamentNotFoundException если турнир отсутствует
     * @throws TournamentOrganizerMismatchException если текущий пользователь не организатор турнира
     * @throws TournamentAlreadyStartedException если дата начала турнира наступила
     * @throws DrawStateException если жеребьёвка уже утверждена
     * @throws TournamentTeamNotFoundException если команда отсутствует
     */
    List<TournamentTeam> add(long userId, long tournamentId, long teamId);
}
