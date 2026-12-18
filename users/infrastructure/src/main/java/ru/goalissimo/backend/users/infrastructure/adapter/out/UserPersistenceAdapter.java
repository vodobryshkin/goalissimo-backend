package ru.goalissimo.backend.users.infrastructure.adapter.out;

import java.util.Set;
import java.util.function.LongConsumer;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.users.application.exception.RegistrationTeamNotFound;
import ru.goalissimo.backend.users.application.exception.UserEmailAlreadyExists;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;
import ru.goalissimo.backend.users.application.port.out.UserRegisterOutPort;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.OrganizerProfile;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
import ru.goalissimo.backend.users.domain.model.RefereeProfile;
import ru.goalissimo.backend.users.domain.model.UserModel;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.UserEntity;
import ru.goalissimo.backend.users.infrastructure.persistence.mapper.UserPersistenceMapper;
import ru.goalissimo.backend.users.infrastructure.persistence.repository.UserRepository;

/**
 * Адаптер хранения учётных записей через Spring Data JPA.
 */
@Repository
public class UserPersistenceAdapter implements UserRegisterOutPort {

    private static final String USERNAME_UNIQUE_CONSTRAINT = "users_username_key";
    private static final String EMAIL_UNIQUE_CONSTRAINT = "users_email_key";
    private static final String REQUEST_TEAM_CONSTRAINT = "coach_team_requests_team_fk";

    private final UserRepository userRepository;
    private final UserPersistenceMapper userPersistenceMapper;

    /**
     * Создаёт адаптер хранения пользователей.
     *
     * @param userRepository репозиторий пользователей
     * @param userPersistenceMapper преобразование доменной модели и JPA-сущности
     */
    public UserPersistenceAdapter(
            UserRepository userRepository,
            UserPersistenceMapper userPersistenceMapper
    ) {
        this.userRepository = userRepository;
        this.userPersistenceMapper = userPersistenceMapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean existsByUsername(String username) {
        return userRepository.existsByUsername(username);
    }

    /**
     * Сохраняет учётную запись и назначенную роль в одной транзакции.
     * При ошибке сохранения запись и назначение роли откатываются вместе.
     *
     * @param user новая учётная запись
     * @param role назначенная сервером роль
     * @return сохранённая учётная запись с идентификатором
     * @throws UserNameAlreadyExist если нарушено ограничение уникальности логина
     */
    @Override
    @Transactional
    public UserModel save(UserModel user, UserRole role) {
        return persist(user, Set.of(role), null);
    }

    /**
     * Сохраняет учётную запись, базовую роль и профиль игрока в одной транзакции.
     * При ошибке сохранения все изменения откатываются.
     *
     * @param user новая учётная запись
     * @param role базовая роль
     * @param profile профиль игрока
     * @return сохранённая учётная запись с идентификатором
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    @Override
    @Transactional
    public UserModel savePlayer(UserModel user, UserRole role, PlayerProfile profile) {
        var handedness = profile.getHandedness();
        return persist(user, Set.of(role), userId -> userRepository.insertPlayer(
                userId, profile.getHeightMeters(), profile.getWeightKilograms(),
                handedness == null ? null : handedness.name()
        ));
    }

    /**
     * Сохраняет учётную запись, базовую роль, профиль тренера и запрос в одной транзакции.
     * При ошибке сохранения все изменения откатываются.
     *
     * @param user новая учётная запись
     * @param role базовая роль
     * @param profile профиль тренера
     * @return сохранённая учётная запись с идентификатором
     * @throws RegistrationTeamNotFound если выбранная команда отсутствует
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    @Override
    @Transactional
    public UserModel saveCoach(UserModel user, UserRole role, CoachProfile profile) {
        return persist(user, Set.of(role), userId -> userRepository.insertCoachAndTeamRequest(
                userId, profile.getQualificationLevel(), profile.getCoachesSince(),
                profile.getTeamId()
        ));
    }

    /**
     * Сохраняет учётную запись, базовую роль и профиль судьи в одной транзакции.
     * При ошибке все изменения откатываются.
     *
     * @param user новая учётная запись
     * @param role базовая роль
     * @param profile профиль судьи
     * @return сохранённая учётная запись с идентификатором
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    @Override
    @Transactional
    public UserModel saveReferee(UserModel user, UserRole role, RefereeProfile profile) {
        return persist(user, Set.of(role), userId -> userRepository.insertReferee(
                userId, profile.getQualificationLevel(), profile.getRefereeSince()
        ));
    }

    /**
     * Сохраняет учётную запись, назначенные роли и профиль организатора в одной транзакции.
     * При ошибке все изменения откатываются.
     *
     * @param user новая учётная запись
     * @param roles назначенные сервером роли
     * @param profile профиль организатора
     * @return сохранённая учётная запись с идентификатором
     * @throws UserEmailAlreadyExists если адрес уже занят
     * @throws UserNameAlreadyExist если логин уже занят
     */
    @Override
    @Transactional
    public UserModel saveOrganizer(UserModel user, Set<UserRole> roles, OrganizerProfile profile) {
        return persist(user, roles, userId -> userRepository.insertOrganizer(
                userId, profile.getContactEmail(), profile.getContactPhone()
        ));
    }

    private UserModel persist(UserModel user, Set<UserRole> roles, LongConsumer saveProfile) {
        UserEntity entity = userPersistenceMapper.toEntity(user);
        try {
            // Проверяем ограничение сразу, даже если запись участвует во внешней транзакции.
            UserEntity saved = userRepository.saveAndFlush(entity);
            roles.forEach(role -> userRepository.insertAuthority(saved.getId(), role.name()));
            if (saveProfile != null) {
                saveProfile.accept(saved.getId());
            }
            return userPersistenceMapper.toModel(saved);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation) {
                String constraint = violation.getConstraintName();
                if (USERNAME_UNIQUE_CONSTRAINT.equals(constraint)) {
                    throw new UserNameAlreadyExist(exception);
                }
                if (saveProfile != null && EMAIL_UNIQUE_CONSTRAINT.equals(constraint)) {
                    throw new UserEmailAlreadyExists(exception);
                }
                if (REQUEST_TEAM_CONSTRAINT.equals(constraint)) {
                    throw new RegistrationTeamNotFound(exception);
                }
            }
            throw exception;
        }
    }
}
