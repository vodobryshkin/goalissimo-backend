package ru.goalissimo.backend.users.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.users.domain.model.RoleApplicationStatus;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.RoleApplicationEntity;

/**
 * Хранит заявки пользователей на дополнительные роли.
 */
public interface RoleApplicationRepository extends JpaRepository<RoleApplicationEntity, Long> {

    /**
     * Проверяет наличие профиля игрока.
     */
    @Query(value =
            """
            SELECT EXISTS (SELECT 1 FROM players WHERE user_id = :user)
            """, nativeQuery = true)
    boolean hasPlayer(@Param("user") long user);

    /**
     * Проверяет наличие профиля тренера.
     */
    @Query(value =
            """
            SELECT EXISTS (SELECT 1 FROM coaches WHERE user_id = :user)
            """, nativeQuery = true)
    boolean hasCoach(@Param("user") long user);

    /**
     * Проверяет наличие профиля судьи.
     */
    @Query(value =
            """
            SELECT EXISTS (SELECT 1 FROM referees WHERE user_id = :user)
            """, nativeQuery = true)
    boolean hasReferee(@Param("user") long user);

    /**
     * Блокирует выбранную команду до сохранения профиля. Для отсутствующей команды результат
     * пуст.
     */
    @Query(value =
            """
            SELECT team_id FROM teams WHERE team_id = :team FOR KEY SHARE
            """, nativeQuery = true)
    Optional<Long> lockRequestedTeam(@Param("team") long team);

    /**
     * Возвращает заявки пользователя от новых к старым.
     */
    List<RoleApplicationEntity> findByApplicantIdOrderByIdDesc(long applicantId);

    /**
     * Возвращает заявки с выбранным статусом в порядке подачи.
     */
    List<RoleApplicationEntity> findByStatusOrderById(RoleApplicationStatus status);

    /**
     * Фиксирует решение. Возвращает ноль, если ожидающей заявки с таким ID нет.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value =
            """
            UPDATE role_applications SET status = :status, reviewer_id = :reviewer, reviewed_at = now()
            WHERE application_id = :id AND status = 'PENDING'
            """, nativeQuery = true)
    int reviewPending(
            @Param("id") long id,
            @Param("status") String status,
            @Param("reviewer") long reviewer
    );

    /**
     * Сохраняет профиль игрока по одобренной заявке.
     */
    @Modifying
    @Query(value =
            """
            INSERT INTO players (user_id, height_meters, weight_kilograms, handedness)
            SELECT applicant_id, height_meters, weight_kilograms, handedness
            FROM role_applications WHERE application_id = :id
            ON CONFLICT (user_id) DO UPDATE SET height_meters = EXCLUDED.height_meters,
                weight_kilograms = EXCLUDED.weight_kilograms, handedness = EXCLUDED.handedness
            """, nativeQuery = true)
    void savePlayer(@Param("id") long id);

    /**
     * Сохраняет профиль тренера и заявку на привязку к команде.
     */
    @Modifying
    @Query(value =
            """
            WITH saved_coach AS (
                INSERT INTO coaches (user_id, coach_qualification_level, coaches_since)
                SELECT applicant_id, qualification_level, active_since
                FROM role_applications WHERE application_id = :id
                ON CONFLICT (user_id) DO UPDATE SET
                    coach_qualification_level = EXCLUDED.coach_qualification_level,
                    coaches_since = EXCLUDED.coaches_since
                RETURNING coach_id
            )
            INSERT INTO coach_team_requests (coach_id, team_id)
            SELECT coach_id, team_id FROM saved_coach
            CROSS JOIN role_applications WHERE application_id = :id
            ON CONFLICT (coach_id) DO UPDATE SET team_id = EXCLUDED.team_id
            """, nativeQuery = true)
    void saveCoach(@Param("id") long id);

    /**
     * Сохраняет профиль судьи по одобренной заявке.
     */
    @Modifying
    @Query(value =
            """
            INSERT INTO referees (user_id, referee_qualification_level, referee_since)
            SELECT applicant_id, qualification_level, active_since
            FROM role_applications WHERE application_id = :id
            ON CONFLICT (user_id) DO UPDATE SET
                referee_qualification_level = EXCLUDED.referee_qualification_level,
                referee_since = EXCLUDED.referee_since
            """, nativeQuery = true)
    void saveReferee(@Param("id") long id);
}
