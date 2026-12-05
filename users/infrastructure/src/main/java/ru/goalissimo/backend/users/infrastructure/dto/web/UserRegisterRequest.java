package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * Данные запроса на регистрацию учётной записи.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRegisterRequest {

    /** Логин пользователя. */
    @NotBlank
    private String username;

    /** Исходный пароль пользователя. */
    @NotBlank
    @ToString.Exclude
    private String password;
}
