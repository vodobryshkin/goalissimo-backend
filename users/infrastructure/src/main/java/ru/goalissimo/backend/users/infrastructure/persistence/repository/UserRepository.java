package ru.goalissimo.backend.users.infrastructure.persistence.repository;

import java.math.BigDecimal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    /**
     * Назначает пользователю роль в текущей транзакции.
     *
     * @param userId идентификатор сохранённой учётной записи
     * @param authorityTitle код роли
     */
    @Modifying
    @Query(value = "INSERT INTO authorities (user_id, authority_title) "
            + "VALUES (:userId, :authorityTitle)", nativeQuery = true)
    void insertAuthority(
            @Param("userId") Long userId,
            @Param("authorityTitle") String authorityTitle
    );

    /**
     * Создаёт профиль игрока в текущей транзакции.
     *
     * @param userId идентификатор учётной записи
     * @param heightMeters рост в метрах или null
     * @param weightKilograms вес в килограммах или null
     * @param handedness ведущая сторона или null
     */
    @Modifying
    @Query(value = "INSERT INTO players (user_id, height_meters, weight_kilograms, handedness) "
            + "VALUES (:userId, :heightMeters, :weightKilograms, :handedness)", nativeQuery = true)
    void insertPlayer(
            @Param("userId") Long userId,
            @Param("heightMeters") BigDecimal heightMeters,
            @Param("weightKilograms") BigDecimal weightKilograms,
            @Param("handedness") String handedness
    );
}
