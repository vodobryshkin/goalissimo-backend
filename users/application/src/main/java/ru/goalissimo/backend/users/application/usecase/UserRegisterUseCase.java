package ru.goalissimo.backend.users.application.usecase;

import java.util.Set;
import ru.goalissimo.backend.users.application.dto.CoachRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.OrganizerRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.PlayerRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.RefereeRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.UserRegisterResult;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;
import ru.goalissimo.backend.users.application.port.in.UserRegisterInPort;
import ru.goalissimo.backend.users.application.port.out.PasswordHasherOutPort;
import ru.goalissimo.backend.users.application.port.out.UserRegisterOutPort;
import ru.goalissimo.backend.users.domain.model.UserModel;
import ru.goalissimo.backend.users.domain.model.UserModel.Gender;
import ru.goalissimo.backend.users.domain.model.UserRole;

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

    /**
     * {@inheritDoc}
     */
    @Override
    public UserRegisterResult register(String username, String password) {
        String hash = hashNewUsersPassword(username, password);
        UserModel saved = userRegisterOutPort.save(
                UserModel.register(username, hash), UserRole.ROLE_USER
        );
        return new UserRegisterResult(saved.getId(), saved.getUsername());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserRegisterResult registerPlayer(PlayerRegistrationCommand command) {
        UserModel user = createUser(
                command.getUsername(), command.getPassword(), command.getFullName(),
                command.getEmail(), command.getGender()
        );
        UserModel saved = userRegisterOutPort.savePlayer(
                user, UserRole.ROLE_USER, command.getProfile()
        );
        return new UserRegisterResult(saved.getId(), saved.getUsername());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserRegisterResult registerCoach(CoachRegistrationCommand command) {
        UserModel user = createUser(
                command.getUsername(), command.getPassword(), command.getFullName(),
                command.getEmail(), command.getGender()
        );
        UserModel saved = userRegisterOutPort.saveCoach(
                user, UserRole.ROLE_USER, command.getProfile()
        );
        return new UserRegisterResult(saved.getId(), saved.getUsername());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserRegisterResult registerReferee(RefereeRegistrationCommand command) {
        UserModel user = createUser(
                command.getUsername(), command.getPassword(), command.getFullName(),
                command.getEmail(), command.getGender()
        );
        UserModel saved = userRegisterOutPort.saveReferee(
                user, UserRole.ROLE_USER, command.getProfile()
        );
        return new UserRegisterResult(saved.getId(), saved.getUsername());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserRegisterResult registerOrganizer(OrganizerRegistrationCommand command) {
        UserModel user = createUser(
                command.getUsername(), command.getPassword(), command.getFullName(),
                command.getEmail(), command.getGender()
        );
        UserModel saved = userRegisterOutPort.saveOrganizer(
                user, Set.of(UserRole.ROLE_USER, UserRole.ROLE_ORGANIZER), command.getProfile()
        );
        return new UserRegisterResult(saved.getId(), saved.getUsername());
    }

    private UserModel createUser(
            String username, String password, String fullName, String email, Gender gender
    ) {
        String hash = hashNewUsersPassword(username, password);
        return new UserModel(null, username, fullName, gender, hash, email, null, null);
    }

    private String hashNewUsersPassword(String username, String password) {
        UserModel.validateUsername(username);
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("PASSWORD_REQUIRED");
        }
        if (userRegisterOutPort.existsByUsername(username)) {
            throw new UserNameAlreadyExist();
        }

        return passwordHasherOutPort.hash(password);
    }
}
