package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.List;
import java.util.Optional;

/**
 * Исходящий порт чтения и сохранения состава команды для турнира.
 */
public interface TournamentRosterOutPort {

    /**
     * Возвращает минимальный размер состава и удерживает участие до конца транзакции.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return размер состава или пустой результат, если команда не участвует в турнире
     */
    Optional<Integer> playersPerTeam(long tournamentId, long teamId);

    /**
     * Возвращает ранее утверждённых футболистов.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return идентификаторы футболистов или пустой список, если состав ещё не утверждён
     */
    List<Long> confirmedPlayers(long tournamentId, long teamId);

    /**
     * Сохраняет текущий состав команды, удерживаемой блокировкой.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return идентификаторы сохранённых футболистов
     */
    List<Long> save(long tournamentId, long teamId);
}
