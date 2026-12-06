package ru.goalissimo.backend.users.application.dto;

import lombok.Data;
import lombok.ToString;
import ru.goalissimo.backend.users.domain.model.RefereeProfile;
import ru.goalissimo.backend.users.domain.model.UserModel.Gender;

/**
 * Данные для создания учётной записи и профиля судьи.
 */
@Data
public final class RefereeRegistrationCommand {

    private final String username;
    @ToString.Exclude
    private final String password;
    private final String fullName;
    private final String email;
    private final Gender gender;
    private final RefereeProfile profile;
}
