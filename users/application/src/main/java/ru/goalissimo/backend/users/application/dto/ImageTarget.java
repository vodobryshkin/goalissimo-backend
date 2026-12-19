package ru.goalissimo.backend.users.application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * Владелец изображения, определённый по проверенному JWT.
 */
@Data
@AllArgsConstructor
public class ImageTarget {

    private final long userId;
    private final Long teamId;

    /**
     * Создаёт адрес аватара текущего пользователя.
     *
     * @param userId идентификатор из JWT
     */
    public ImageTarget(long userId) {
        this(userId, null);
    }

    /**
     * Возвращает постоянный путь чтения изображения через API.
     *
     * @return ссылка для клиента
     */
    public String path() {
        return teamId == null ? "/api/v1/auth/me/avatar" : "/api/v1/teams/" + teamId + "/logo";
    }

    /**
     * Возвращает пространство ключей владельца.
     *
     * @return префикс ключа в бакете
     */
    public String prefix() {
        return teamId == null ? "avatars/" + userId + "/" : "logos/" + teamId + "/";
    }
}
