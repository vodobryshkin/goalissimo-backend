package ru.goalissimo.backend.tournaments.application.port.in;

import java.util.Optional;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;

/**
 * Входной порт получения результата жеребьёвки для расписания.
 */
@FunctionalInterface
public interface FindConfirmedTournamentDrawInPort {

    /**
     * Возвращает только утверждённое распределение команд.
     *
     * @param tournamentId идентификатор турнира
     * @return снимок или пустой результат, если утверждённого распределения ещё нет
     */
    Optional<DrawSnapshot> findConfirmed(long tournamentId);
}
