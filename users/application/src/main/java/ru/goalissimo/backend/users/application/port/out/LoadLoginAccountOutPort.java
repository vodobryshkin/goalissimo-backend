package ru.goalissimo.backend.users.application.port.out;

import java.util.Optional;
import ru.goalissimo.backend.users.application.dto.LoginAccount;

/**
 * Исходящий порт поиска данных для входа.
 */
@FunctionalInterface
public interface LoadLoginAccountOutPort {

    /**
     * Возвращает учётную запись с хешем пароля и назначенными ролями.
     *
     * @param username логин
     * @return данные для проверки входа или пустой результат, если логин не найден
     */
    Optional<LoginAccount> findByUsername(String username);
}
