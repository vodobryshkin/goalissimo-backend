package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;

/**
 * Состояние жеребьёвки для определённой версии списка команд.
 */
@Data
public final class DrawSnapshot {

    private final long id;
    private final long tournamentId;
    private final long rosterRevision;
    private final DrawPhase phase;
    private final List<List<Long>> pots;
    private final DrawLayout layout;
}
