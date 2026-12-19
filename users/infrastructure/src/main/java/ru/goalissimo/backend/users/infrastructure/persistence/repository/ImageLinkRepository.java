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
}
