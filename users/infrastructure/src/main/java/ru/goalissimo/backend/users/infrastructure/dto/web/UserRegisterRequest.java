package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.util.StringUtils;
import ru.goalissimo.backend.users.domain.model.UserModel;
import ru.goalissimo.backend.users.domain.model.UserModel.Gender;

/**
 * Данные запроса на регистрацию учётной записи.
 */
@Data
@NoArgsConstructor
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

    /**
     * Полное имя пользователя.
     */
    @Size(max = 255, message = "FULL_NAME_TOO_LONG")
    private String fullName;

    /**
     * Электронная почта пользователя.
     */
    @Email(message = "INVALID_EMAIL")
    @Size(max = 255, message = "EMAIL_TOO_LONG")
    private String email;

    /**
     * Пол пользователя.
     */
    private Gender gender;

    /**
     * Запрошенная категория регистрации.
     */
    private RequestedRole requestedRole;

    /**
     * Данные профиля игрока.
     */
    @Valid
    private PlayerProfileRequest player;

    /**
     * Данные профиля тренера.
     */
    @Valid
    private CoachProfileRequest coach;

    /**
     * Создаёт запрос на базовую регистрацию.
     *
     * @param username логин
     * @param password исходный пароль
     */
    public UserRegisterRequest(String username, String password) {
        this.username = username;
        this.password = password;
    }

    /**
     * Проверяет соответствие профиля выбранной категории регистрации.
     *
     * @return true, если набор полей соответствует выбранному варианту регистрации
     */
    @AssertTrue(message = "INVALID_REGISTRATION_PROFILE")
    public boolean isRoleProfileValid() {
        if (requestedRole == null) {
            return player == null && coach == null && fullName == null && email == null
                    && gender == null;
        }
        boolean profileMatches = switch (requestedRole) {
            case PLAYER -> player != null && coach == null;
            case COACH -> coach != null && player == null;
        };
        return profileMatches && StringUtils.hasText(fullName)
                && StringUtils.hasText(email) && gender != null;
    }

    /**
     * Категория, выбранная пользователем при регистрации.
     */
    public enum RequestedRole {
        PLAYER,
        COACH
    }
}
