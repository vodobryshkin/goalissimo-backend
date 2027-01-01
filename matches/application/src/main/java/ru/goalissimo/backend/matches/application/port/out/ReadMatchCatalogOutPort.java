package ru.goalissimo.backend.matches.application.port.out;

import java.time.Instant;
import java.util.Optional;
import ru.goalissimo.backend.matches.application.dto.MatchDetails;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.dto.MatchPage;

/** Читает результаты и карточки опубликованных матчей из хранилища. */
public interface ReadMatchCatalogOutPort {

    /** Читает подтверждённые результаты матчей, завершившихся к заданному моменту. */
    MatchPage findResults(Instant endedBy, String query, int page, int size);

    /** Читает завершённые матчи без подтверждённого счёта в пределах прав пользователя. */
    MatchPage findPendingResults(
            Instant endedBy, MatchEditor editor, String query, int page, int size
    );

    /** Читает опубликованный матч по идентификатору. */
    Optional<MatchDetails> findById(long matchId, Instant now);
}
