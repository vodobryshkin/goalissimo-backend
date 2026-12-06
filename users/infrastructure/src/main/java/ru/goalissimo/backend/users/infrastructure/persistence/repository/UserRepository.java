package ru.goalissimo.backend.users.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.UserEntity;

/**
 * Репозиторий учётных записей в базе данных.
 */
@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    /**
     * Проверяет наличие учётной записи с указанным логином.
     *
     * @param username логин
     * @return true, если запись существует
     */
    boolean existsByUsername(String username);
}
