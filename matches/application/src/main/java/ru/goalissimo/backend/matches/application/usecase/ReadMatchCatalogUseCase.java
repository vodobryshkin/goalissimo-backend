package ru.goalissimo.backend.matches.application.usecase;

import java.time.Clock;
import java.util.Optional;
import ru.goalissimo.backend.matches.application.dto.MatchDetails;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.dto.MatchPage;
import ru.goalissimo.backend.matches.application.port.in.ReadMatchCatalogInPort;
import ru.goalissimo.backend.matches.application.port.out.ReadMatchCatalogOutPort;

/** Загружает завершённые матчи и карточки матчей. */
public final class ReadMatchCatalogUseCase implements ReadMatchCatalogInPort {

    private final ReadMatchCatalogOutPort matches;
    private final Clock clock;

    /**
     * Создаёт сценарии чтения матчей.
     *
     * @param matches хранилище опубликованных матчей
     * @param clock источник текущего времени
     */
    public ReadMatchCatalogUseCase(ReadMatchCatalogOutPort matches, Clock clock) {
        this.matches = matches;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public MatchPage listResults(String query, int page, int size) {
        return matches.findResults(clock.instant(), query.strip(), page, size);
    }

    /** {@inheritDoc} */
    @Override
    public MatchPage listPendingResults(MatchEditor editor, String query, int page, int size) {
        return matches.findPendingResults(clock.instant(), editor, query.strip(), page, size);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<MatchDetails> findById(long matchId) {
        return matches.findById(matchId, clock.instant());
    }
}
