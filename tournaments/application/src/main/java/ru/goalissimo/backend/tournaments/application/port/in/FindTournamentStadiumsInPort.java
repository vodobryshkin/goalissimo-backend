package ru.goalissimo.backend.tournaments.application.port.in;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;

/**
 * Входной порт чтения привязанных площадок для сценария расписания.
 */
@FunctionalInterface
public interface FindTournamentStadiumsInPort {

    /**
     * Возвращает общий идентификатор каждой площадки, адрес и доступность для турнира.
     *
     * @param tournamentId идентификатор турнира
     * @return площадки и их интервалы или пустой список без привязок
     */
    List<TournamentStadium> findForScheduling(long tournamentId);
}
