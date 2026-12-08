package ru.goalissimo.backend.users.application.port.out;

import java.time.Instant;
import java.util.Optional;

/**
 * Сохраняет состояние сеансов и хеши выданных секретов обновления.
 */
public interface UserSessionOutPort {

    /**
     * Сохраняет новый сеанс и его первый хеш в одной транзакции.
     *
     * @param userId идентификатор пользователя
     * @param tokenHash хеш секрета обновления
     * @param expiresAt окончание срока сеанса
     */
    void create(long userId, String tokenHash, Instant expiresAt);

    /**
     * Заменяет хеш в одной транзакции или закрывает сеанс при повторном предъявлении.
     *
     * @param tokenHash хеш предъявленного секрета
     * @param nextHash хеш нового секрета
     * @param now момент проверки срока сеанса
     * @return идентификатор пользователя или пустой результат, если обновление отклонено
     */
    Optional<Long> rotate(String tokenHash, String nextHash, Instant now);

    /**
     * Завершает живой сеанс, которому принадлежит указанный хеш.
     *
     * @param tokenHash хеш предъявленного секрета
     * @param now момент проверки срока сеанса
     * @return признак завершения действующего сеанса
     */
    boolean revoke(String tokenHash, Instant now);
}
