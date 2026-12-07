package ru.goalissimo.backend.tournaments.application.port.in;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.RescheduleMatchCommand;
import ru.goalissimo.backend.tournaments.application.dto.ScheduleDraft;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;

/**
 * Управляет черновиком расписания владельца турнира.
 */
public interface TournamentScheduleDraftInPort {

    /**
     * Создаёт новый черновик из подтверждённой жеребьёвки.
     *
     * @param userId идентификатор владельца
     * @param tournamentId идентификатор турнира
     * @param durationMinutes продолжительность каждого матча
     * @return новая версия черновика
     */
    ScheduleDraft generateDraft(long userId, long tournamentId, int durationMinutes);

    /**
     * Возвращает текущий черновик владельцу.
     *
     * @param userId идентификатор владельца
     * @param tournamentId идентификатор турнира
     * @return черновик со всеми матчами
     */
    ScheduleDraft get(long userId, long tournamentId);

    /**
     * Меняет начало и стадион матча с сохранением его продолжительности.
     *
     * @param userId идентификатор владельца
     * @param tournamentId идентификатор турнира
     * @param draftId идентификатор текущего черновика
     * @param matchId идентификатор матча в черновике
     * @param command новое время и стадион
     * @return черновик с обновлённым матчем
     */
    ScheduleDraft move(long userId, long tournamentId, long draftId, long matchId,
                       RescheduleMatchCommand command);

    /**
     * Атомарно публикует проверенный черновик и закрывает его.
     * При ошибке опубликованное расписание и черновик сохраняются.
     *
     * @param userId идентификатор владельца
     * @param tournamentId идентификатор турнира
     * @param draftId идентификатор черновика
     * @return актуальные опубликованные матчи
     */
    List<ScheduledMatch> publish(long userId, long tournamentId, long draftId);
}
