package ru.goalissimo.backend.users.application.port.in;

import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.application.exception.InvalidLoginCredentials;

/**
 * Входной порт проверки логина и пароля.
 */
@FunctionalInterface
public interface UserLoginInPort {

    /**
     * Проверяет учётные данные пользователя.
     *
     * @param username логин
     * @param password исходный пароль
     * @return идентификатор, логин и назначенные роли пользователя
     * @throws InvalidLoginCredentials если логин не найден или пароль не совпадает
     */
    UserLoginResult login(String username, String password);
}
