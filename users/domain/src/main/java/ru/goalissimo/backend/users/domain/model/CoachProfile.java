package ru.goalissimo.backend.users.domain.model;

import java.time.LocalDate;
import lombok.Getter;

/**
 * Данные тренера и выбранной при регистрации команды.
 */
@Getter
public final class CoachProfile implements RoleProfile {

    private final long teamId;
    private final String qualificationLevel;
    private final LocalDate coachesSince;

    /**
     * Создаёт профиль тренера и данные запроса на привязку к команде.
     *
     * @param teamId идентификатор выбранной команды
     * @param qualificationLevel квалификация тренера
     * @param coachesSince дата начала тренерской деятельности или null
     * @throws IllegalArgumentException если идентификатор команды или квалификация недопустимы
     */
    public CoachProfile(long teamId, String qualificationLevel, LocalDate coachesSince) {
        if (teamId <= 0) {
            throw new IllegalArgumentException("INVALID_TEAM_ID");
        }
        if (qualificationLevel == null || qualificationLevel.isBlank()) {
            throw new IllegalArgumentException("COACH_QUALIFICATION_REQUIRED");
        }
        this.teamId = teamId;
        this.qualificationLevel = qualificationLevel;
        this.coachesSince = coachesSince;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserRole role() {
        return UserRole.ROLE_COACH;
    }
}
