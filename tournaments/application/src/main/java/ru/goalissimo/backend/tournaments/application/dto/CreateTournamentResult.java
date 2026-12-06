package ru.goalissimo.backend.tournaments.application.dto;

import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;

/**
 * Идентификатор и параметры сохранённого турнира.
 */
@Data
public final class CreateTournamentResult {

    private final long id;
    private final Tournament tournament;
}
