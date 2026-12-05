package ru.goalissimo.backend.users.infrastructure.adapter.out;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;
import ru.goalissimo.backend.users.application.port.out.UserRegisterOutPort;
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
        UserEntity entity = userPersistenceMapper.toEntity(user);
        try {
            // Проверяем ограничение сразу, даже если запись участвует во внешней транзакции.
            UserEntity saved = userRepository.saveAndFlush(entity);
            userRepository.insertAuthority(saved.getId(), role.name());
            return userPersistenceMapper.toModel(saved);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && USERNAME_UNIQUE_CONSTRAINT.equals(violation.getConstraintName())) {
                throw new UserNameAlreadyExist(exception);
            }
            throw exception;
        }
    }
}
