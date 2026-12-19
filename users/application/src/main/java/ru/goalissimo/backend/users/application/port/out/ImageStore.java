package ru.goalissimo.backend.users.application.port.out;

/**
 * Хранит содержимое изображений по неизменяемым ключам.
 */
public interface ImageStore {

    /**
     * Записывает новый объект.
     *
     * @param key уникальный ключ версии
     * @param bytes содержимое
     * @param contentType тип изображения
     */
    void put(String key, byte[] bytes, String contentType);

    /**
     * Возвращает содержимое сохранённого объекта.
     *
     * @param key ключ версии
     * @return байты изображения
     */
    byte[] read(String key);

    /**
     * По возможности удаляет версию, которая уже снята с публикации.
     *
     * @param key прежний ключ
     */
    void discard(String key);
}
