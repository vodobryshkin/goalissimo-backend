package ru.goalissimo.backend.matches.application.port.in;

import java.util.Optional;
import ru.goalissimo.backend.matches.application.dto.MatchDetails;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.dto.MatchPage;

/** Просмотр завершённых матчей и карточки опубликованного матча. */
public interface ReadMatchCatalogInPort {

    /** Возвращает страницу завершённых матчей с подтверждённым счётом. */
    MatchPage listResults(String query, int page, int size);

    /** Возвращает завершённые матчи, итоговый счёт которых может внести пользователь. */
    MatchPage listPendingResults(MatchEditor editor, String query, int page, int size);

    /** Возвращает карточку опубликованного матча по идентификатору. */
    Optional<MatchDetails> findById(long matchId);
}
