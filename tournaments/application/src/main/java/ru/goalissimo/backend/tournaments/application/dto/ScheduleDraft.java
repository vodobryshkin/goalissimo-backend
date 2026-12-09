package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;

/**
 * Актуальный черновик с идентификатором версии и матчами.
 */
@Data
public final class ScheduleDraft {

    private final long id;
    private final List<ScheduledMatch> matches;
}
