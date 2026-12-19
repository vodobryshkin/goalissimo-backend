package ru.goalissimo.backend.users.application.dto;

import lombok.Data;

/**
 * Владелец изображения, определённый по проверенному JWT.
 */
@Data
public class ImageTarget {

    private final long userId;

    /**
     * Возвращает постоянный путь чтения изображения через API.
     *
     * @return ссылка для клиента
     */
    public String path() {
        return "/api/v1/auth/me/avatar";
    }

    /**
     * Возвращает пространство ключей владельца.
     *
     * @return префикс ключа в бакете
     */
    public String prefix() {
        return "avatars/" + userId + "/";
    }
}
