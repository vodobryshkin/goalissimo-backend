package ru.goalissimo.backend.users.infrastructure.dto.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import ru.goalissimo.backend.users.domain.model.PlayerProfile.Handedness;
import ru.goalissimo.backend.users.domain.model.RoleApplicationStatus;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Содержит состояние заявки на дополнительную роль.
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class RoleApplicationResponse {

    private final long id;
    private final long applicantId;
    private final UserRole role;
    private final RoleApplicationStatus status;

    /**
     * Данные, приложенные при подаче. Возвращаются в списках для заявок с новым профилем.
     */
    private final Profile profile;

    /**
     * Содержит поля исходного профиля игрока, тренера или судьи.
     */
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static final class Profile {

        private final BigDecimal heightMeters;
        private final BigDecimal weightKilograms;
        private final Handedness handedness;
        private final String qualificationLevel;
        private final LocalDate activeSince;
        private final Long teamId;
    }
}
