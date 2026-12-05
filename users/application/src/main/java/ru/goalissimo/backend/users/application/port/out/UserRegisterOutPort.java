package ru.goalissimo.backend.users.application.port.out;

import ru.goalissimo.backend.users.domain.model.UserModel;

/**
 * Исходящий порт поиска и сохранения учётных записей.
 */
public interface UserRegisterOutPort {

    /**
     * Проверяет, занят ли логин.
     *
     * @param username логин
     * @return true, если учётная запись с таким логином существует
     */
    boolean existsByUsername(String username);

    /**
     * Сохраняет новую учётную запись.
     *
     * @param user новая учётная запись
     * @return сохранённая учётная запись с присвоенным идентификатором
     */
    UserModel save(UserModel user);
}
