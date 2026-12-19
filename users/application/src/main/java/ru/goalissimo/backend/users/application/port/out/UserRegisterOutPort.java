package ru.goalissimo.backend.users.application.port.out;

import java.util.Set;
import ru.goalissimo.backend.users.application.exception.RegistrationTeamNotFound;
import ru.goalissimo.backend.users.application.exception.UserEmailAlreadyExists;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.OrganizerProfile;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
import ru.goalissimo.backend.users.domain.model.RefereeProfile;
import ru.goalissimo.backend.users.domain.model.UserModel;
import ru.goalissimo.backend.users.domain.model.UserRole;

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
     * Сохраняет новую учётную запись вместе с назначенной ролью.
     *
     * @param user новая учётная запись
     * @param role назначенная сервером роль
     * @return сохранённая учётная запись с присвоенным идентификатором
     * @throws UserNameAlreadyExist если логин уже занят на момент сохранения
     */
    UserModel save(UserModel user, UserRole role);

    /**
     * Сохраняет учётную запись, роль и профиль игрока вместе.
     *
     * @param user новая учётная запись
     * @param role базовая роль
     * @param profile профиль игрока
     * @return сохранённая учётная запись с идентификатором
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    UserModel savePlayer(UserModel user, UserRole role, PlayerProfile profile);

    /**
     * Сохраняет учётную запись, базовую роль, профиль тренера и запрос на привязку.
     *
     * @param user новая учётная запись
     * @param role базовая роль
     * @param profile профиль тренера
     * @return сохранённая учётная запись с идентификатором
     * @throws RegistrationTeamNotFound если выбранная команда отсутствует
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    UserModel saveCoach(UserModel user, UserRole role, CoachProfile profile);

    /**
     * Сохраняет учётную запись, базовую роль и профиль судьи.
     *
     * @param user новая учётная запись
     * @param role базовая роль
     * @param profile профиль судьи
     * @return сохранённая учётная запись с идентификатором
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    UserModel saveReferee(UserModel user, UserRole role, RefereeProfile profile);

    /**
     * Сохраняет учётную запись, назначенные роли и профиль организатора одной операцией.
     * При ошибке все изменения откатываются.
     *
     * @param user новая учётная запись
     * @param roles назначенные сервером роли
     * @param profile профиль организатора
     * @return сохранённая учётная запись с идентификатором
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    UserModel saveOrganizer(UserModel user, Set<UserRole> roles, OrganizerProfile profile);
}
