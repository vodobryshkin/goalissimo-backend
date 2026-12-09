package ru.goalissimo.backend.tournaments.domain.model;

import java.util.List;
import lombok.Getter;

/**
 * Распределение команд для одного из форматов турнира.
 */
@Getter
public final class DrawLayout {

    private final TournamentFormat format;
    private final List<Long> seedOrder;
    private final List<List<Long>> cupSlots;
    private final List<List<Long>> groups;

    /**
     * Создаёт снимок распределения со списками в порядке посева, сетки или групп.
     * Слот кубка с одним идентификатором означает пропуск раунда.
     *
     * @param format формат турнира
     * @param seedOrder порядок команд чемпионата
     * @param cupSlots пары и пропуски стартового раунда кубка в порядке сетки
     * @param groups составы групп по порядку
     */
    public DrawLayout(
            TournamentFormat format,
            List<Long> seedOrder,
            List<List<Long>> cupSlots,
            List<List<Long>> groups
    ) {
        this.format = format;
        this.seedOrder = List.copyOf(seedOrder);
        this.cupSlots = cupSlots.stream().map(List::copyOf).toList();
        this.groups = groups.stream().map(List::copyOf).toList();
    }
}
