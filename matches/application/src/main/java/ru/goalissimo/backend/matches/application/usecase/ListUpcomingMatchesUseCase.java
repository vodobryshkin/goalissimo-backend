package ru.goalissimo.backend.matches.application.usecase;

import java.time.Clock;
import ru.goalissimo.backend.matches.application.dto.UpcomingMatchPage;
import ru.goalissimo.backend.matches.application.port.in.ListUpcomingMatchesInPort;
import ru.goalissimo.backend.matches.application.port.out.FindUpcomingMatchesOutPort;

/**
 * Загружает ближайшие матчи относительно текущего времени сервера.
 */
public final class ListUpcomingMatchesUseCase implements ListUpcomingMatchesInPort {

    private final FindUpcomingMatchesOutPort matches;
    private final Clock clock;

    /**
     * Создаёт сценарий просмотра ближайших матчей.
     *
     * @param matches хранилище опубликованных матчей
     * @param clock источник текущего времени
     */
    public ListUpcomingMatchesUseCase(FindUpcomingMatchesOutPort matches, Clock clock) {
        this.matches = matches;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public UpcomingMatchPage list(String query, int page, int size) {
        return matches.findStartingFrom(clock.instant(), query.strip(), page, size);
    }
}
