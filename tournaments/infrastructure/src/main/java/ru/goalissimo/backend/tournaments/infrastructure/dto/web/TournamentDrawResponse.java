package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.util.List;
import lombok.Data;
import ru.goalissimo.backend.tournaments.application.dto.DrawPhase;

/**
 * Состояние жеребьёвки турнира.
 */
@Data
public final class TournamentDrawResponse {

    /**
     * Идентификатор состояния, передаваемый при подтверждении.
     */
    private final long id;

    /**
     * Идентификатор турнира.
     */
    private final long tournamentId;

    /**
     * Этап подготовки жеребьёвки.
     */
    private final DrawPhase phase;

    /**
     * Корзины в порядке посева или пустой список.
     */
    private final List<List<Long>> pots;

    /**
     * Распределение, отсутствующее до подтверждения корзин.
     */
    private final TournamentDrawLayoutResponse layout;
}
