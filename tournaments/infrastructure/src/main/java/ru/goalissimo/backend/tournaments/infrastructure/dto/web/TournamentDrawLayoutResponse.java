package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.util.List;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/**
 * Распределение команд в черновике или утверждённом результате.
 */
@Data
public final class TournamentDrawLayoutResponse {

    /**
     * Формат турнира.
     */
    private final TournamentFormat format;

    /**
     * Порядок посева чемпионата.
     */
    private final List<Long> seedOrder;

    /**
     * Слоты стартового раунда кубка. Один идентификатор означает пропуск раунда.
     */
    private final List<List<Long>> cupSlots;

    /**
     * Команды по группам в порядке нумерации.
     */
    private final List<List<Long>> groups;
}
