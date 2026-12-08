package ru.goalissimo.backend.users.domain.model;

import java.time.LocalDate;
import lombok.Getter;

/**
 * Квалификация и опыт судьи, указанные при регистрации.
 */
@Getter
public final class RefereeProfile implements RoleProfile {

    private final String qualificationLevel;
    private final LocalDate refereeSince;

    /**
     * Создаёт профиль судьи.
     *
     * @param qualificationLevel квалификация судьи
     * @param refereeSince дата начала судейской деятельности или null
     * @throws IllegalArgumentException если квалификация отсутствует или пуста
     */
    public RefereeProfile(String qualificationLevel, LocalDate refereeSince) {
        if (qualificationLevel == null || qualificationLevel.isBlank()) {
            throw new IllegalArgumentException("REFEREE_QUALIFICATION_REQUIRED");
        }
        this.qualificationLevel = qualificationLevel;
        this.refereeSince = refereeSince;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserRole role() {
        return UserRole.ROLE_REFEREE;
    }
}
