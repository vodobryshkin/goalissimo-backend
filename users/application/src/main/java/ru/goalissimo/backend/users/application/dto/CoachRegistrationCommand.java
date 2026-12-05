package ru.goalissimo.backend.users.application.dto;

import lombok.Data;
import lombok.ToString;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.UserModel.Gender;

/**
 * Данные для создания учётной записи и профиля тренера.
 */
@Data
public final class CoachRegistrationCommand {

    private final String username;
    @ToString.Exclude
    private final String password;
    private final String fullName;
    private final String email;
    private final Gender gender;
    private final CoachProfile profile;
}
