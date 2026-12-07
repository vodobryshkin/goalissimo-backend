package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.util.List;
import lombok.Data;

/**
 * Рабочая версия расписания, доступная владельцу турнира.
 */
@Data
public final class ScheduleDraftResponse {

    /**
     * Идентификатор черновика для переноса матчей и публикации.
     */
    private final long id;

    /**
     * Матчи с идентификаторами внутри рабочей версии.
     */
    private final List<ScheduledMatchResponse> matches;
}
