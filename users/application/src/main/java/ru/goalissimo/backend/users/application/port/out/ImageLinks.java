package ru.goalissimo.backend.users.application.port.out;

import java.util.function.Function;
import ru.goalissimo.backend.users.application.dto.ImageReference;
import ru.goalissimo.backend.users.application.dto.ImageTarget;

/**
 * Хранит ссылки и сериализует доступ к изображению владельца.
 */
public interface ImageLinks {

    /**
     * Проверяет доступ и выполняет действие под блокировкой записи владельца.
     * Публикация ссылки фиксируется вместе с действием, при ошибке откатывается.
     *
     * @param target владелец и текущий пользователь
     * @param action действие с текущей ссылкой
     * @param <T> тип результата
     * @return результат после фиксации транзакции
     */
    <T> T locked(ImageTarget target, Function<ImageReference, T> action);

    /**
     * Сохраняет постоянную ссылку и ключ в уже заблокированной записи.
     *
     * @param target владелец
     * @param key новый ключ
     */
    void publish(ImageTarget target, String key);
}
