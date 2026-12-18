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
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
import ru.goalissimo.backend.users.domain.model.RefereeProfile;
import ru.goalissimo.backend.users.domain.model.RoleApplicationStatus;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Заявка на роль с данными профиля на момент подачи.
 */
@Entity
@Table(name = "role_applications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoleApplicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "application_id")
    private Long id;

    @Column(name = "applicant_id")
    private long applicantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role")
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private RoleApplicationStatus status;

    @Column(name = "reuse_profile")
    private boolean reuseProfile;

    @Column(name = "height_meters")
    private BigDecimal heightMeters;

    @Column(name = "weight_kilograms")
    private BigDecimal weightKilograms;

    @Enumerated(EnumType.STRING)
    @Column(name = "handedness")
    private PlayerProfile.Handedness handedness;

    @Column(name = "qualification_level")
    private String qualification;

    @Column(name = "active_since")
    private LocalDate activeSince;

    @Column(name = "team_id")
    private Long teamId;

    /**
     * Создаёт заявку. Пустой профиль означает, что у заявителя уже есть профиль для этой роли.
     */
    public static RoleApplicationEntity pending(long applicantId, UserRole role,
            RoleProfile profile) {
        var entity = new RoleApplicationEntity();
        entity.applicantId = applicantId;
        entity.role = role;
        entity.status = RoleApplicationStatus.PENDING;
        entity.reuseProfile = profile == null;
        switch (profile) {
            case PlayerProfile player -> {
                entity.heightMeters = player.getHeightMeters();
                entity.weightKilograms = player.getWeightKilograms();
                entity.handedness = player.getHandedness();
            }
            case CoachProfile coach -> {
                entity.qualification = coach.getQualificationLevel();
                entity.activeSince = coach.getCoachesSince();
                entity.teamId = coach.getTeamId();
            }
            case RefereeProfile referee -> {
                entity.qualification = referee.getQualificationLevel();
                entity.activeSince = referee.getRefereeSince();
            }
            case null -> {
                // Заявитель использует существующий профиль.
            }
        }
        return entity;
    }
}
