package ru.goalissimo.backend.users.application.dto;

import lombok.Data;

/**
 * Клиентская ссылка и внутренний ключ загруженного объекта. Оба поля допускают null.
 */
@Data
public class ImageReference {

    private final String link;
    private final String key;
}
