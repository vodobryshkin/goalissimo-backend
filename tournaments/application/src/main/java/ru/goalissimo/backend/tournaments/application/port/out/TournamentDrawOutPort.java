package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.List;
import java.util.Optional;
import ru.goalissimo.backend.tournaments.application.dto.DrawPhase;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;

/**
 * Исходящий порт хранения состояний жеребьёвки турниров.
 */
public interface TournamentDrawOutPort {

    /**
     * Возвращает последнюю сохранённую версию состава турнира.
     *
     * @param tournamentId идентификатор существующего турнира
     * @return версия списка участников
     */
    long rosterRevision(long tournamentId);

    /**
     * Возвращает последнее состояние жеребьёвки.
     *
     * @param tournamentId идентификатор турнира
     * @return состояние или пустой результат, если жеребьёвки ещё нет
     */
    Optional<DrawSnapshot> find(long tournamentId);

    /**
     * Создаёт состояние с новым идентификатором, заменяя устаревший черновик.
     *
     * @param tournamentId идентификатор заблокированного турнира
     * @param rosterRevision версия состава, участвовавшего в расчёте
     * @param phase этап подготовки
     * @param pots корзины или пустой список
     * @param layout результат расчёта или null до подтверждения корзин
     * @return новый идентификатор
     */
    long replace(long tournamentId, long rosterRevision, DrawPhase phase, List<List<Long>> pots,
                 DrawLayout layout);

    /**
     * Сохраняет переход на новый этап без смены идентификатора жеребьёвки.
     *
     * @param snapshot новое состояние заблокированного турнира
     */
    void update(DrawSnapshot snapshot);
}
