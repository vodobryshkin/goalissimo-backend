package ru.goalissimo.backend.users.infrastructure.persistence.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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

    /**
     * Создаёт профиль тренера и сохраняет запрос на привязку к команде.
     *
     * @param userId идентификатор учётной записи
     * @param qualificationLevel квалификация тренера
     * @param coachesSince дата начала тренерской деятельности или null
     * @param teamId идентификатор выбранной команды
     */
    @Modifying
    @Query(value =
            """
            WITH new_coach AS (
                INSERT INTO coaches (user_id, coach_qualification_level, coaches_since)
                VALUES (:userId, :qualificationLevel, :coachesSince)
                RETURNING coach_id
            )
            INSERT INTO coach_team_requests (coach_id, team_id)
            SELECT coach_id, :teamId FROM new_coach
            """, nativeQuery = true)
    void insertCoachAndTeamRequest(
            @Param("userId") Long userId,
            @Param("qualificationLevel") String qualificationLevel,
            @Param("coachesSince") LocalDate coachesSince,
            @Param("teamId") long teamId
    );

    /**
     * Создаёт профиль судьи в текущей транзакции.
     *
     * @param userId идентификатор учётной записи
     * @param qualificationLevel квалификация судьи
     * @param refereeSince дата начала судейской деятельности или null
     */
    @Modifying
    @Query(value = "INSERT INTO referees (user_id, referee_qualification_level, referee_since) "
            + "VALUES (?1, ?2, ?3)", nativeQuery = true)
    void insertReferee(
            Long userId,
            String qualificationLevel,
            LocalDate refereeSince
    );

    /**
     * Создаёт профиль организатора в текущей транзакции.
     *
     * @param userId идентификатор учётной записи
     * @param contactEmail контактный адрес электронной почты или null
     * @param contactPhone контактный телефон или null
     */
    @Modifying
    @Query(value = "INSERT INTO organizers (user_id, contact_email, contact_phone) "
            + "VALUES (?1, ?2, ?3)", nativeQuery = true)
    void insertOrganizer(Long userId, String contactEmail, String contactPhone);

    /**
     * Возвращает назначенные роли пользователя.
     */
    @Query(value =
            """
            SELECT authority_title FROM authorities WHERE user_id = :applicant
            """, nativeQuery = true)
    List<String> findRoleTitles(@Param("applicant") long applicant);

    /**
     * Блокирует учётную запись на время подачи или рассмотрения заявки.
     */
    @Query(value =
            """
            SELECT user_id FROM users WHERE user_id = :applicant FOR NO KEY UPDATE
            """, nativeQuery = true)
    Optional<Long> lockApplicant(@Param("applicant") long applicant);

    /**
     * Выдаёт роль при её отсутствии.
     */
    @Modifying
    @Query(value =
            """
            INSERT INTO authorities (user_id, authority_title) VALUES (:applicant, :role)
            ON CONFLICT (user_id, authority_title) DO NOTHING
            """, nativeQuery = true)
    void grantRole(@Param("applicant") long applicant, @Param("role") String role);
}
