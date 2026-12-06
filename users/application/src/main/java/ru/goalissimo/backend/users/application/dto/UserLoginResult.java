package ru.goalissimo.backend.users.application.dto;

import java.util.Set;
import lombok.Data;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Данные пользователя, успешно подтвердившего учётные данные.
 */
@Data
public final class UserLoginResult {

    private final Long id;
    private final String username;
    private final Set<UserRole> roles;

    /**
     * Создаёт результат успешной проверки учётных данных.
     *
     * @param id идентификатор пользователя
     * @param username сохранённый логин
     * @param roles назначенные пользователю роли, пустой набор означает отсутствие ролей
     */
    public UserLoginResult(Long id, String username, Set<UserRole> roles) {
        this.id = id;
        this.username = username;
        this.roles = Set.copyOf(roles);
    }
}
