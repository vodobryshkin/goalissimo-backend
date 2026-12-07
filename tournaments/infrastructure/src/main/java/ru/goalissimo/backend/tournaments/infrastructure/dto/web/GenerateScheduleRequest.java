package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * Параметры генерации актуального расписания.
 */
@Data
public class GenerateScheduleRequest {

    /**
     * Продолжительность каждого матча в минутах.
     */
    @NotNull
    @Positive
    private Integer durationMinutes;
}
