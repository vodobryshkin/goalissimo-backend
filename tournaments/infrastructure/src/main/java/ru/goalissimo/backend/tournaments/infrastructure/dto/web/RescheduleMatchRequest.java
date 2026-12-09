package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.OffsetDateTime;
import lombok.Data;

/**
 * Новый стадион и время начала матча с явным часовым сдвигом.
 */
@Data
public class RescheduleMatchRequest {

    /**
     * Идентификатор доступного стадиона турнира.
     */
    @NotNull
    @Positive
    private Long stadiumId;

    /**
     * Время начала с часовым сдвигом.
     */
    @NotNull
    private OffsetDateTime start;
}
