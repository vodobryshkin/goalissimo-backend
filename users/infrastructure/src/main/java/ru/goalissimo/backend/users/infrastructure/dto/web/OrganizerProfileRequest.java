package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Контактные данные для регистрации организатора.
 */
@Data
public class OrganizerProfileRequest {

    /**
     * Контактный адрес электронной почты.
     */
    @Email(message = "INVALID_ORGANIZER_CONTACT_EMAIL")
    @Size(max = 255, message = "ORGANIZER_CONTACT_EMAIL_TOO_LONG")
    private String contactEmail;

    /**
     * Контактный телефон.
     */
    @Size(max = 255, message = "ORGANIZER_CONTACT_PHONE_TOO_LONG")
    private String contactPhone;
}
