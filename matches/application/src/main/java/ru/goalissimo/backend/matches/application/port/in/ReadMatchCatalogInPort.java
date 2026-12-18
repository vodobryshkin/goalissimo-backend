package ru.goalissimo.backend.matches.application.port.in;

import ru.goalissimo.backend.matches.application.dto.MatchPage;

/** Просмотр завершённых матчей. */
public interface ReadMatchCatalogInPort {

    /** Возвращает страницу завершённых матчей с подтверждённым счётом. */
    MatchPage listResults(String query, int page, int size);

}
