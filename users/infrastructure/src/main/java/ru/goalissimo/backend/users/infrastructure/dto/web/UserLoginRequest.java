package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;
import ru.goalissimo.backend.users.domain.model.UserModel;

/**
 * Учётные данные для входа по логину и паролю.
 */
@Data
public class UserLoginRequest {

    /**
     * Логин пользователя.
     */
    @NotBlank(message = "USERNAME_REQUIRED")
    @Size(max = UserModel.MAX_USERNAME_LENGTH, message = "USERNAME_TOO_LONG")
    private String username;

    /**
     * Исходный пароль пользователя.
     */
    @NotBlank(message = "PASSWORD_REQUIRED")
    @ToString.Exclude
    private String password;
}
