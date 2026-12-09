package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Реквизиты стадиона с необязательным списком начальных окон турнира.
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CreateTournamentStadiumRequest extends StadiumDetailsRequest {

    /**
     * Начальные окна доступности стадиона для этого турнира.
     */
    private List<@NotNull @Valid StadiumWindowRequest> windows;
}
