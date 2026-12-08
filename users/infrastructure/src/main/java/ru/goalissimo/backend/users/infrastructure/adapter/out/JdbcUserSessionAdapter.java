package ru.goalissimo.backend.users.infrastructure.adapter.out;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.users.application.port.out.UserSessionOutPort;

/**
 * Сохраняет сеансы PostgreSQL через Spring JDBC.
 */
@Repository
public class JdbcUserSessionAdapter implements UserSessionOutPort {

    private static final String HASH_PARAM = "hash";
    private static final String INSERT_SESSION =
            """
            INSERT INTO user_sessions (user_id, expires_at) VALUES (:userId, :expiresAt)
            RETURNING session_id
            """;
    private static final String LOCK_ACTIVE_SESSION =
            """
            SELECT s.session_id, s.user_id
            FROM user_sessions s JOIN user_refresh_tokens t ON s.session_id = t.session_id
            WHERE t.token_hash = :hash AND NOT s.revoked AND s.expires_at > :now
            FOR UPDATE OF s
            """;
    private static final String REVOKE_BY_TOKEN =
            """
            UPDATE user_sessions SET revoked = true
            WHERE NOT revoked AND expires_at > :now
              AND session_id = (SELECT session_id FROM user_refresh_tokens WHERE token_hash = :hash)
            """;
    private static final String INSERT_TOKEN =
            """
            INSERT INTO user_refresh_tokens (session_id, token_hash) VALUES (:sessionId, :hash)
            """;

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер для хранения сеансов.
     *
     * @param jdbc клиент Spring JDBC
     */
    public JdbcUserSessionAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Сохраняет сеанс и первый хеш. Ошибка записи откатывает обе операции.
     *
     * @param userId идентификатор пользователя
     * @param tokenHash хеш первого секрета
     * @param expiresAt окончание срока сеанса
     */
    @Override
    @Transactional
    public void create(long userId, String tokenHash, Instant expiresAt) {
        UUID id = jdbc.sql(INSERT_SESSION)
                .param("userId", userId)
                .param("expiresAt", expiresAt.atOffset(ZoneOffset.UTC))
                .query(UUID.class)
                .single();
        insertToken(id, tokenHash);
    }

    /**
     * Помечает предыдущий хеш использованным и сохраняет новый в одной транзакции.
     * Повторное предъявление использованного хеша закрывает сеанс.
     *
     * @param tokenHash хеш предъявленного секрета
     * @param nextHash хеш нового секрета
     * @param now момент проверки срока сеанса
     * @return идентификатор пользователя или пустой результат при отказе
     */
    @Override
    @Transactional
    public Optional<Long> rotate(String tokenHash, String nextHash, Instant now) {
        // Блокировка сеанса упорядочивает обновления между собой и с выходом.
        var session = jdbc.sql(LOCK_ACTIVE_SESSION)
                .param(HASH_PARAM, tokenHash)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .query((row, rowNumber) -> new LockedSession(
                        row.getObject("session_id", UUID.class), row.getLong("user_id")))
                .optional();
        if (session.isEmpty()) {
            return Optional.empty();
        }

        var active = session.get();
        int consumed = jdbc.sql(
                "UPDATE user_refresh_tokens SET used = true WHERE token_hash = :hash AND NOT used")
                .param(HASH_PARAM, tokenHash)
                .update();
        if (consumed == 0) {
            jdbc.sql("UPDATE user_sessions SET revoked = true WHERE session_id = :sessionId")
                    .param("sessionId", active.id)
                    .update();
            return Optional.empty();
        }

        insertToken(active.id, nextHash);
        return Optional.of(active.userId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean revoke(String tokenHash, Instant now) {
        return jdbc.sql(REVOKE_BY_TOKEN)
                .param(HASH_PARAM, tokenHash)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update() == 1;
    }

    private void insertToken(UUID sessionId, String tokenHash) {
        jdbc.sql(INSERT_TOKEN)
                .param("sessionId", sessionId)
                .param(HASH_PARAM, tokenHash)
                .update();
    }

    private static final class LockedSession {

        private final UUID id;
        private final long userId;

        private LockedSession(UUID id, long userId) {
            this.id = id;
            this.userId = userId;
        }
    }
}
