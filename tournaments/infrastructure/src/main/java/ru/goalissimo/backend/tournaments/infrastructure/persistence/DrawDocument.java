package ru.goalissimo.backend.tournaments.infrastructure.persistence;

import java.util.List;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/**
 * Содержимое JSON-снимка жеребьёвки в PostgreSQL.
 */
@Data
public final class DrawDocument {

    private List<List<Long>> pots;
    private TournamentFormat format;
    private List<Long> seedOrder;
    private List<List<Long>> cupSlots;
    private List<List<Long>> groups;
}
