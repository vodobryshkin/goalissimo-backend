package ru.goalissimo.backend.users.application.port.out;

/**
 * Исходящий порт проверки пароля.
 */
@FunctionalInterface
public interface PasswordVerifierOutPort {

    /**
     * Сравнивает исходный пароль с хешем.
     * При отсутствии хеша выполняет проверку с подставным хешем.
     *
     * @param rawPassword исходный пароль
     * @param storedHash сохранённый хеш или null, если учётная запись отсутствует
     * @return true, если пароль соответствует использованному хешу
     */
    boolean matches(String rawPassword, String storedHash);
}
