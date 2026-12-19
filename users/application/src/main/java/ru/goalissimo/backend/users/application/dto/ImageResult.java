package ru.goalissimo.backend.users.application.dto;

import lombok.Data;
import lombok.ToString;

/**
 * Содержимое загруженного изображения или ранее сохранённая ссылка.
 */
@Data
public class ImageResult {

    @ToString.Exclude
    private final byte[] bytes;
    private final String contentType;
    private final String redirect;
}
