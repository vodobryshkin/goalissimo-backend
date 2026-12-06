package ru.goalissimo.backend.users.application.port.out;

import java.util.Optional;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;

/**
 * Читает данные пользователя для выпуска нового токена доступа.
 */
@FunctionalInterface
public interface LoadSessionUserOutPort {

    /**
     * Возвращает пользователя с актуальными ролями.
     *
     * @param userId идентификатор пользователя
     * @return данные пользователя или пустой результат, если учётная запись удалена
     */
    Optional<UserLoginResult> findById(long userId);
}
