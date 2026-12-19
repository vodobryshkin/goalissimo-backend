package ru.goalissimo.backend.users.infrastructure.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import ru.goalissimo.backend.users.application.dto.ImageReference;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.UserEntity;

/**
 * Читает и обновляет ссылки на изображения под блокировкой владельца.
 */
public interface ImageLinkRepository extends Repository<UserEntity, Long> {

    /**
     * Блокирует учётную запись до завершения операции с аватаром.
     *
     * @param userId идентификатор владельца аватара
     * @return текущая ссылка и ключ или пустой результат для отсутствующего пользователя
     */
    @Query(value = "SELECT avatar_link, avatar_object_key FROM users WHERE user_id = ?1 FOR UPDATE",
            nativeQuery = true)
    Optional<ImageReference> lockAvatar(long userId);

    /**
     * Сохраняет ссылку и ключ аватара в текущей транзакции.
     *
     * @param userId идентификатор заблокированной учётной записи
     * @param link ссылка на аватар
     * @param key ключ загруженного объекта
     */
    @Modifying
    @Query(value = "UPDATE users SET avatar_link = ?2, avatar_object_key = ?3 WHERE user_id = ?1",
            nativeQuery = true)
    void updateAvatar(long userId, String link, String key);

    /**
     * Блокирует команду до завершения операции с логотипом.
     *
     * @param teamId идентификатор команды
     * @return ссылка и ключ логотипа или пустой результат для отсутствующей команды
     */
    @Query(value = "SELECT logo_link, logo_object_key FROM teams WHERE team_id = ?1 FOR UPDATE",
            nativeQuery = true)
    Optional<ImageReference> lockLogo(long teamId);

    /**
     * Блокирует подтверждённую связь тренера с командой до завершения транзакции.
     *
     * @param userId идентификатор пользователя
     * @param teamId идентификатор команды
     * @return идентификатор тренера или пустой результат при отсутствии связи
     */
    @Query(value =
            """
            SELECT c.coach_id FROM coaches c JOIN teams_coaches tc USING (coach_id)
            WHERE c.user_id = ?1 AND tc.team_id = ?2 FOR SHARE OF c, tc
            """, nativeQuery = true)
    Optional<Long> lockCoach(long userId, long teamId);

    /**
     * Сохраняет ссылку и ключ логотипа в текущей транзакции.
     *
     * @param teamId идентификатор заблокированной команды
     * @param link ссылка на логотип
     * @param key ключ загруженного объекта
     */
    @Modifying
    @Query(value = "UPDATE teams SET logo_link = ?2, logo_object_key = ?3 WHERE team_id = ?1",
            nativeQuery = true)
    void updateLogo(long teamId, String link, String key);
}
