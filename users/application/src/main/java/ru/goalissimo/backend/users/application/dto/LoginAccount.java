package ru.goalissimo.backend.users.application.dto;

import java.util.Set;
import lombok.Data;
import lombok.ToString;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Данные учётной записи для проверки входа.
 */
@Data
public final class LoginAccount {

    private final Long id;
    private final String username;
    @ToString.Exclude
    private final String passwordHash;
    private final Set<UserRole> roles;

    /**
     * Создаёт данные учётной записи из хранилища.
     *
     * @param id идентификатор пользователя
     * @param username сохранённый логин
     * @param passwordHash сохранённый хеш пароля
     * @param roles назначенные пользователю роли, пустой набор означает отсутствие ролей
     */
    public LoginAccount(Long id, String username, String passwordHash, Set<UserRole> roles) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.roles = Set.copyOf(roles);
    }
}
