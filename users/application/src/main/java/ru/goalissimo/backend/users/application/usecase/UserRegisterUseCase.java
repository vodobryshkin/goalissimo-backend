package ru.goalissimo.backend.users.application.usecase;

import ru.goalissimo.backend.users.application.dto.UserRegisterResult;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;
import ru.goalissimo.backend.users.application.port.in.UserRegisterInPort;
import ru.goalissimo.backend.users.application.port.out.PasswordHasherOutPort;
import ru.goalissimo.backend.users.application.port.out.UserRegisterOutPort;
import ru.goalissimo.backend.users.domain.model.UserModel;

/**
 * Сценарий регистрации пользователя с проверкой логина и хешированием пароля.
 */
public class UserRegisterUseCase implements UserRegisterInPort {

    private final UserRegisterOutPort userRegisterOutPort;
    private final PasswordHasherOutPort passwordHasherOutPort;

    /**
     * Создаёт сценарий регистрации.
     *
     * @param userRegisterOutPort поиск и сохранение учётных записей
     * @param passwordHasherOutPort вычисление хеша пароля
     */
    public UserRegisterUseCase(
            UserRegisterOutPort userRegisterOutPort,
            PasswordHasherOutPort passwordHasherOutPort
    ) {
        this.userRegisterOutPort = userRegisterOutPort;
        this.passwordHasherOutPort = passwordHasherOutPort;
    }

    /** {@inheritDoc} */
    @Override
    public UserRegisterResult register(String username, String password) {
        UserModel.validateUsername(username);
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Пароль обязателен");
        }
        if (userRegisterOutPort.existsByUsername(username)) {
            throw new UserNameAlreadyExist("Пользователь с таким логином уже существует");
        }

        String passwordHash = passwordHasherOutPort.hash(password);
        UserModel saved = userRegisterOutPort.save(UserModel.register(username, passwordHash));

        return new UserRegisterResult(saved.id(), saved.username());
    }
}
