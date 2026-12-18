package ru.goalissimo.backend.users.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.goalissimo.backend.users.domain.model.PlayerProfile.Handedness;

/**
 * Запись профиля игрока в PostgreSQL.
 */
@Entity
@Table(name = "players")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlayerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "player_id")
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "height_meters")
    private BigDecimal heightMeters;

    @Column(name = "weight_kilograms")
    private BigDecimal weightKilograms;

    @Enumerated(EnumType.STRING)
    @Column(name = "handedness")
    private Handedness handedness;
}
