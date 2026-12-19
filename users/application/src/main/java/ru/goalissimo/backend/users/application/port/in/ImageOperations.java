package ru.goalissimo.backend.users.application.port.in;

import ru.goalissimo.backend.users.application.dto.ImageResult;
import ru.goalissimo.backend.users.application.dto.ImageTarget;

/**
 * Чтение и замена изображений через личный кабинет.
 */
public interface ImageOperations {

    /**
     * Возвращает изображение или прежнюю ссылку.
     *
     * @param target владелец и текущий пользователь
     * @return содержимое или адрес перенаправления
     * @throws java.util.NoSuchElementException если изображение отсутствует
     */
    ImageResult read(ImageTarget target);

    /**
     * Записывает файл и публикует ссылку после успешной загрузки.
     *
     * @param target владелец и текущий пользователь
     * @param bytes файл PNG или JPEG
     */
    void replace(ImageTarget target, byte[] bytes);
}
