package ru.goalissimo.backend.users.application.port.out;

/**
 * Исходящий порт вычисления хеша пароля.
 */
@FunctionalInterface
public interface PasswordHasherOutPort {

    /**
     * Вычисляет хеш пароля для хранения в учётной записи.
     *
     * @param rawPassword исходный пароль
     * @return хеш с параметрами алгоритма и солью
     */
    String hash(String rawPassword);
}
