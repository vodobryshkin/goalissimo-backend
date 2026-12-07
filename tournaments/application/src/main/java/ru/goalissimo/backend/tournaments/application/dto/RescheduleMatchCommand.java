package ru.goalissimo.backend.tournaments.application.dto;

import java.time.Instant;
import lombok.Data;

/**
 * Новое место и начало матча с сохранением его продолжительности.
 */
@Data
public final class RescheduleMatchCommand {

    private final long stadiumId;
    private final Instant start;
}
