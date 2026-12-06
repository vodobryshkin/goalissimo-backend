package ru.goalissimo.backend.users.application.port.in;

import ru.goalissimo.backend.users.application.dto.UserRegisterResult;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;

/**
 * Входной порт регистрации учётной записи.
 */
@FunctionalInterface
public interface UserRegisterInPort {

    /**
     * Регистрирует пользователя и сохраняет хеш переданного пароля.
     *
     * @param username логин
     * @param password исходный пароль
     * @return идентификатор и логин сохранённого пользователя
     * @throws IllegalArgumentException если логин недопустим или пароль отсутствует либо пуст
     * @throws UserNameAlreadyExist если логин уже занят
     */
    UserRegisterResult register(String username, String password);
}
