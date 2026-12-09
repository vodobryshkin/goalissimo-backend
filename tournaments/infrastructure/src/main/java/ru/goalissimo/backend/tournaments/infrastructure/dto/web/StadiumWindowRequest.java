package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import lombok.Data;

/**
 * Полуоткрытое окно доступности. Обе границы содержат часовой сдвиг.
 */
@Data
public class StadiumWindowRequest {

    /**
     * Включённая граница окна.
     */
    @NotNull
    private OffsetDateTime start;

    /**
     * Исключённая граница окна.
     */
    @NotNull
    private OffsetDateTime end;
}
