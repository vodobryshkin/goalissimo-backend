package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.Map;
import lombok.Data;

/**
 * Параметры запуска жеребьёвки.
 */
@Data
public final class StartTournamentDrawRequest {

    /**
     * Целые оценки по идентификаторам всех участников для формирования корзин.
     */
    private Map<@Positive Long, @NotNull Integer> ratings;
}
