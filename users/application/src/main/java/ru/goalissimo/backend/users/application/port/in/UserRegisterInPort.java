package ru.goalissimo.backend.users.application.port.in;

import ru.goalissimo.backend.users.application.dto.CoachRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.OrganizerRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.PlayerRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.RefereeRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.UserRegisterResult;
import ru.goalissimo.backend.users.application.exception.RegistrationTeamNotFound;
import ru.goalissimo.backend.users.application.exception.UserEmailAlreadyExists;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;

/**
 * Входной порт регистрации учётной записи.
 */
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

    /**
     * Регистрирует учётную запись с профилем игрока и базовой ролью.
     *
     * @param command данные учётной записи и профиля
     * @return идентификатор и логин сохранённого игрока
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    UserRegisterResult registerPlayer(PlayerRegistrationCommand command);

    /**
     * Регистрирует учётную запись и сохраняет запрос тренера на привязку к команде.
     *
     * @param command данные учётной записи и профиля
     * @return идентификатор и логин сохранённого тренера
     * @throws RegistrationTeamNotFound если выбранная команда отсутствует
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    UserRegisterResult registerCoach(CoachRegistrationCommand command);

    /**
     * Регистрирует учётную запись с профилем судьи и базовой ролью.
     *
     * @param command данные учётной записи и профиля
     * @return идентификатор и логин сохранённого судьи
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    UserRegisterResult registerReferee(RefereeRegistrationCommand command);

    /**
     * Регистрирует учётную запись с профилем организатора и ролями ROLE_USER и ROLE_ORGANIZER.
     *
     * @param command данные учётной записи и профиля
     * @return идентификатор и логин сохранённого организатора
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    UserRegisterResult registerOrganizer(OrganizerRegistrationCommand command);
}
