package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;

/**
 * Хранит матчи турнира и координирует использование общих ресурсов.
 */
public interface TournamentScheduleOutPort {

    /**
     * Блокирует команды и стадионы до конца транзакции сохранения расписания.
     *
     * @param teamIds идентификаторы команд
     * @param stadiumIds идентификаторы общих площадок
     */
    void lockResources(List<Long> teamIds, List<Long> stadiumIds);

    /**
     * Возвращает занятость хотя бы одной переданной команды или площадки.
     *
     * @param tournamentId идентификатор турнира, матчи которого сейчас обновляются
     * @param teamIds идентификаторы команд
     * @param stadiumIds идентификаторы общих площадок
     * @return размещения в других турнирах
     */
    List<MatchPlacement> findOccupied(long tournamentId, List<Long> teamIds, List<Long> stadiumIds);

    /**
     * Сохраняет размещение пар подтверждённой жеребьёвки без дублирования матчей.
     *
     * @param tournamentId идентификатор турнира
     * @param matches все размещённые матчи
     */
    void save(long tournamentId, List<MatchPlacement> matches);

    /**
     * Возвращает сохранённые матчи по времени начала.
     *
     * @param tournamentId идентификатор турнира
     * @return матчи с командами, временем и площадками
     */
    List<ScheduledMatch> findAll(long tournamentId);

    /**
     * Проверяет участие пользователя через связь его игрока или тренера с командой турнира.
     *
     * @param tournamentId идентификатор турнира
     * @param userId идентификатор пользователя
     * @return true, если его команда участвует
     */
    boolean isParticipant(long tournamentId, long userId);
}
