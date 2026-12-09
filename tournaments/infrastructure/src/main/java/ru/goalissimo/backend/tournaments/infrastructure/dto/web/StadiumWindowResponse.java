package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.time.Instant;
import lombok.Data;

/**
 * Сохранённое полуоткрытое окно, границы которого выражены в UTC.
 */
@Data
public final class StadiumWindowResponse {

    /**
     * Включённая граница окна.
     */
    private final Instant start;

    /**
     * Исключённая граница окна.
     */
    private final Instant end;
}
