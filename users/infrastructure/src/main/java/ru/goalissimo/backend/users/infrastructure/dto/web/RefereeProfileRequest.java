package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.Data;

/**
 * Дополнительные данные регистрации судьи.
 */
@Data
public class RefereeProfileRequest {

    /**
     * Квалификация судьи.
     */
    @NotBlank(message = "REFEREE_QUALIFICATION_REQUIRED")
    @Size(max = 255, message = "REFEREE_QUALIFICATION_TOO_LONG")
    private String qualificationLevel;

    /**
     * Дата начала судейской деятельности.
     */
    private LocalDate refereeSince;
}
