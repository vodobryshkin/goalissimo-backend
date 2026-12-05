package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.Data;

/**
 * Дополнительные данные регистрации тренера.
 */
@Data
public class CoachProfileRequest {

    /**
     * Идентификатор команды, от имени которой тренер запрашивает доступ.
     */
    @NotNull(message = "TEAM_ID_REQUIRED")
    @Positive(message = "INVALID_TEAM_ID")
    private Long teamId;

    /**
     * Квалификация тренера.
     */
    @NotBlank(message = "COACH_QUALIFICATION_REQUIRED")
    @Size(max = 255, message = "COACH_QUALIFICATION_TOO_LONG")
    private String qualificationLevel;

    /**
     * Дата начала тренерской деятельности.
     */
    private LocalDate coachesSince;
}
