package ru.goalissimo.backend.tournaments.application.port.in;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;

/**
 * Сценарии генерации и просмотра актуального расписания турнира.
 */
public interface TournamentScheduleInPort {

    /**
     * Генерирует и сохраняет расписание из подтверждённой жеребьёвки владельца.
     * При ошибке сохраняется предыдущая версия.
     *
     * @param userId пользователь организатора
     * @param tournamentId идентификатор турнира
     * @param durationMinutes продолжительность матча в минутах
     * @return сохранённые матчи
     */
    List<ScheduledMatch> generate(long userId, long tournamentId, int durationMinutes);

    /**
     * Возвращает расписание владельцу турнира или участнику.
     *
     * @param userId пользователь, запрашивающий расписание
     * @param tournamentId идентификатор турнира
     * @return сохранённые матчи или пустой список до генерации
     */
    List<ScheduledMatch> list(long userId, long tournamentId);
}
