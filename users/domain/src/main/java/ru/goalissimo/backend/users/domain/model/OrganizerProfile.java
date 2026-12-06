package ru.goalissimo.backend.users.domain.model;

import lombok.Getter;

/**
 * Контактные данные организатора.
 */
@Getter
public final class OrganizerProfile {

    private final String contactEmail;
    private final String contactPhone;

    /**
     * Создаёт профиль организатора.
     *
     * @param contactEmail контактный адрес электронной почты или null
     * @param contactPhone контактный телефон или null
     */
    public OrganizerProfile(String contactEmail, String contactPhone) {
        this.contactEmail = contactEmail;
        this.contactPhone = contactPhone;
    }
}
