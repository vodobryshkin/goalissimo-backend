package ru.goalissimo.backend.users.infrastructure.adapter.out;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.users.application.exception.UserEmailAlreadyExists;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;
import ru.goalissimo.backend.users.application.port.out.UserRegisterOutPort;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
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
        return persist(user, role, null);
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
        return persist(user, role, profile);
    }

    private UserModel persist(UserModel user, UserRole role, PlayerProfile profile) {
        UserEntity entity = userPersistenceMapper.toEntity(user);
        try {
            // Проверяем ограничение сразу, даже если запись участвует во внешней транзакции.
            UserEntity saved = userRepository.saveAndFlush(entity);
            userRepository.insertAuthority(saved.getId(), role.name());
            if (profile != null) {
                var handedness = profile.getHandedness();
                userRepository.insertPlayer(
                        saved.getId(), profile.getHeightMeters(), profile.getWeightKilograms(),
                        handedness == null ? null : handedness.name()
                );
            }
            return userPersistenceMapper.toModel(saved);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation) {
                String constraint = violation.getConstraintName();
                if (USERNAME_UNIQUE_CONSTRAINT.equals(constraint)) {
                    throw new UserNameAlreadyExist(exception);
                }
                if (profile != null && "users_email_key".equals(constraint)) {
                    throw new UserEmailAlreadyExists(exception);
                }
            }
            throw exception;
        }
    }
}
