package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

/**
 * Реквизиты стадиона и его первые окна доступности для турнира.
 */
@Data
public final class CreateTournamentStadiumCommand {

    private final StadiumDetails details;
    private final List<StadiumWindow> windows;
}
