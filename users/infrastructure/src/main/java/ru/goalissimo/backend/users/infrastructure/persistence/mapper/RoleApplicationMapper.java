package ru.goalissimo.backend.users.infrastructure.persistence.mapper;

import ru.goalissimo.backend.users.application.dto.RoleApplicationResult;
import ru.goalissimo.backend.users.application.dto.RoleApplicationView;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
import ru.goalissimo.backend.users.domain.model.RefereeProfile;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.RoleApplicationEntity;

/**
 * Преобразует сохранённую заявку в результаты сценариев приложения.
 */
public final class RoleApplicationMapper {

    private RoleApplicationMapper() {
        // Преобразования не требуют состояния.
    }

    /**
     * Возвращает сведения о статусе заявки.
     */
    public static RoleApplicationResult result(RoleApplicationEntity entity) {
        return new RoleApplicationResult(entity.getId(), entity.getApplicantId(),
                entity.getRole(), entity.getStatus());
    }

    /**
     * Возвращает заявку с данными запрошенного профиля.
     */
    public static RoleApplicationView view(RoleApplicationEntity entity) {
        var profile = entity.isReuseProfile() ? null : profile(entity);
        return new RoleApplicationView(result(entity), profile);
    }

    private static RoleProfile profile(RoleApplicationEntity entity) {
        return switch (entity.getRole()) {
            case ROLE_PLAYER -> new PlayerProfile(entity.getHeightMeters(),
                    entity.getWeightKilograms(), entity.getHandedness());
            case ROLE_COACH -> new CoachProfile(entity.getTeamId(),
                    entity.getQualification(), entity.getActiveSince());
            case ROLE_REFEREE -> new RefereeProfile(
                    entity.getQualification(), entity.getActiveSince());
            default -> throw new IllegalArgumentException("ROLE_NOT_REQUESTABLE");
        };
    }
}
