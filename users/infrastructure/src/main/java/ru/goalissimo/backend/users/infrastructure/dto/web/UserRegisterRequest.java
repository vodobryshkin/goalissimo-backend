package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import java.util.stream.Stream;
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
     * Данные профиля судьи.
     */
    @Valid
    private RefereeProfileRequest referee;

    /**
     * Данные профиля организатора.
     */
    @Valid
    private OrganizerProfileRequest organizer;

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
        long profileCount = Stream.of(player, coach, referee, organizer)
                .filter(Objects::nonNull)
                .count();
        if (requestedRole == null) {
            return profileCount == 0 && fullName == null && email == null && gender == null;
        }
        Object selectedProfile = switch (requestedRole) {
            case PLAYER -> player;
            case COACH -> coach;
            case REFEREE -> referee;
            case ORGANIZER -> organizer;
        };
        return profileCount == 1 && selectedProfile != null && StringUtils.hasText(fullName)
                && StringUtils.hasText(email) && gender != null;
    }

    /**
     * Категория, выбранная пользователем при регистрации.
     */
    public enum RequestedRole {
        PLAYER,
        COACH,
        REFEREE,
        ORGANIZER
    }
}
