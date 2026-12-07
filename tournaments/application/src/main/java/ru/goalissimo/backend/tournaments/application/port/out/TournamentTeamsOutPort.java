package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.List;
import java.util.Optional;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeamsResult;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotFoundException;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;

/**
 * Исходящий порт чтения турнира и работы с его составом.
 */
public interface TournamentTeamsOutPort {

    /**
     * Возвращает сохранённый турнир.
     *
     * @param tournamentId идентификатор турнира
     * @return турнир или пустой результат, если он отсутствует
     */
    Optional<Tournament> findTournament(long tournamentId);

    /**
     * Возвращает сохранённый турнир и блокирует его для изменения состава.
     * Блокировка действует до завершения транзакции вызывающего сценария.
     *
     * @param tournamentId идентификатор турнира
     * @return заблокированный турнир или пустой результат, если он отсутствует
     */
    Optional<Tournament> findTournamentForUpdate(long tournamentId);

    /**
     * Проверяет, утверждена ли жеребьёвка для состава турнира.
     *
     * @param tournamentId идентификатор турнира
     * @return признак утверждения жеребьёвки
     */
    boolean isDrawConfirmed(long tournamentId);

    /**
     * Возвращает состав турнира и остальные команды одним согласованным чтением.
     *
     * @param tournamentId идентификатор турнира
     * @return участники и команды, ещё не включённые в состав турнира
     */
    TournamentTeamsResult findSelection(long tournamentId);

    /**
     * Возвращает текущий состав турнира.
     *
     * @param tournamentId идентификатор турнира
     * @return команды турнира или пустой список, если участников нет
     */
    List<TournamentTeam> findParticipants(long tournamentId);

    /**
     * Сохраняет связь команды с турниром, если такой связи ещё нет.
     * Повторные и одновременные вызовы для одной пары сохраняют не более одной связи.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @throws TournamentTeamNotFoundException если команда отсутствует
     */
    void addParticipantIfAbsent(long tournamentId, long teamId);
}
