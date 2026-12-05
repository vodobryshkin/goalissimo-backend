package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import lombok.Data;
import ru.goalissimo.backend.users.domain.model.PlayerProfile.Handedness;

/**
 * Дополнительные данные регистрации игрока.
 */
@Data
public class PlayerProfileRequest {

    /**
     * Рост в метрах.
     */
    @Positive(message = "INVALID_PLAYER_HEIGHT")
    private BigDecimal heightMeters;

    /**
     * Вес в килограммах.
     */
    @Positive(message = "INVALID_PLAYER_WEIGHT")
    private BigDecimal weightKilograms;

    /**
     * Ведущая сторона игрока.
     */
    private Handedness handedness;
}
