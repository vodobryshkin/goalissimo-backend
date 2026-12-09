package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

/**
 * Общий идентификатор площадки, её реквизиты и окна конкретного турнира.
 */
@Data
public final class TournamentStadium {

    private final long stadiumId;
    private final StadiumDetails details;
    private final List<StadiumWindow> windows;
}
