package ru.goalissimo.backend.users.application.usecase;

import ru.goalissimo.backend.users.application.dto.LoginAccount;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.application.exception.InvalidLoginCredentials;
import ru.goalissimo.backend.users.application.port.in.UserLoginInPort;
import ru.goalissimo.backend.users.application.port.out.LoadLoginAccountOutPort;
import ru.goalissimo.backend.users.application.port.out.PasswordVerifierOutPort;

/**
 * Сценарий входа по логину и паролю с получением назначенных ролей.
 */
public class UserLoginUseCase implements UserLoginInPort {

    private final LoadLoginAccountOutPort accounts;
    private final PasswordVerifierOutPort passwordVerifier;

    /**
     * Создаёт сценарий проверки учётных данных.
     *
     * @param accounts поиск учётной записи и её ролей
     * @param passwordVerifier проверка пароля по хешу
     */
    public UserLoginUseCase(
            LoadLoginAccountOutPort accounts,
            PasswordVerifierOutPort passwordVerifier
    ) {
        this.accounts = accounts;
        this.passwordVerifier = passwordVerifier;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserLoginResult login(String username, String password) {
        var account = accounts.findByUsername(username);
        String storedHash = account.map(LoginAccount::getPasswordHash).orElse(null);
        // Вызываем проверку и для отсутствующего логина, чтобы выполнить сравнимую работу.
        if (!passwordVerifier.matches(password, storedHash)) {
            throw new InvalidLoginCredentials();
        }

        LoginAccount verified = account.orElseThrow(InvalidLoginCredentials::new);
        return new UserLoginResult(verified.getId(), verified.getUsername(), verified.getRoles());
    }
}
