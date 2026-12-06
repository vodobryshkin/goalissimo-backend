package ru.goalissimo.backend.users.domain.model;

import java.math.BigDecimal;
import lombok.Getter;

/**
 * Данные игрока, заполняемые при регистрации.
 */
@Getter
public final class PlayerProfile implements RoleProfile {

    private final BigDecimal heightMeters;
    private final BigDecimal weightKilograms;
    private final Handedness handedness;

    /**
     * Создаёт профиль игрока из указанных при регистрации данных.
     *
     * @param heightMeters рост в метрах или null
     * @param weightKilograms вес в килограммах или null
     * @param handedness ведущая сторона или null
     * @throws IllegalArgumentException если рост или вес не положителен
     */
    public PlayerProfile(
            BigDecimal heightMeters,
            BigDecimal weightKilograms,
            Handedness handedness
    ) {
        if (heightMeters != null && heightMeters.signum() <= 0) {
            throw new IllegalArgumentException("INVALID_PLAYER_HEIGHT");
        }
        if (weightKilograms != null && weightKilograms.signum() <= 0) {
            throw new IllegalArgumentException("INVALID_PLAYER_WEIGHT");
        }
        this.heightMeters = heightMeters;
        this.weightKilograms = weightKilograms;
        this.handedness = handedness;
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public UserRole role() {
        return UserRole.ROLE_PLAYER;
    }

    /**
     * Ведущая сторона игрока.
     */
    public enum Handedness {
        LEFT,
        RIGHT,
        BOTH
    }
}
