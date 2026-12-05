package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import ru.goalissimo.backend.users.domain.model.UserModel;

/**
 * Данные запроса на регистрацию учётной записи.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRegisterRequest {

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
