package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.List;
import java.util.Optional;
import ru.goalissimo.backend.tournaments.application.dto.ScheduleDraft;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;

/**
 * Хранит рабочую версию расписания отдельно от опубликованных матчей.
 */
public interface TournamentScheduleDraftOutPort {

    /**
     * Возвращает текущий черновик с матчами или пустой результат.
     *
     * @param tournamentId идентификатор турнира
     * @return актуальный черновик
     */
    Optional<ScheduleDraft> find(long tournamentId);

    /**
     * Заменяет текущий черновик новой версией в транзакции.
     *
     * @param tournamentId идентификатор турнира
     * @param matches рассчитанные пары и слоты
     */
    void replace(long tournamentId, List<MatchPlacement> matches);

    /**
     * Сохраняет новое размещение матча черновика.
     *
     * @param draftId версия черновика
     * @param matchId идентификатор матча черновика
     * @param placement проверенное размещение
     */
    void move(long draftId, long matchId, MatchPlacement placement);

    /**
     * Удаляет черновик только в транзакции с успешной публикацией.
     *
     * @param draftId идентификатор черновика
     */
    void remove(long draftId);
}
