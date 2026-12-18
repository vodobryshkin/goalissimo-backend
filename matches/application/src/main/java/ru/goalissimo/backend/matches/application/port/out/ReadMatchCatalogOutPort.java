package ru.goalissimo.backend.matches.application.port.out;

import java.time.Instant;
import ru.goalissimo.backend.matches.application.dto.MatchPage;

/** Читает результаты опубликованных матчей из хранилища. */
public interface ReadMatchCatalogOutPort {

    /** Читает подтверждённые результаты матчей, завершившихся к заданному моменту. */
    MatchPage findResults(Instant endedBy, String query, int page, int size);

}
