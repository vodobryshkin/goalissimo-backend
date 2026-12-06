package ru.goalissimo.backend.users.infrastructure.adapter.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.users.application.dto.LoginAccount;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.application.port.out.LoadLoginAccountOutPort;
import ru.goalissimo.backend.users.application.port.out.LoadSessionUserOutPort;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Читает данные входа и назначенные роли через Spring JDBC.
 */
@Repository
public class JdbcLoginAccountAdapter implements LoadLoginAccountOutPort, LoadSessionUserOutPort {

    private static final String FIND_ACCOUNT =
            """
            SELECT u.user_id, u.username, u.password_hash, a.authority_title
            FROM users u
            LEFT JOIN authorities a ON a.user_id = u.user_id
            """;

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер чтения данных для входа.
     *
     * @param jdbc клиент Spring JDBC
     */
    public JdbcLoginAccountAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<LoginAccount> findByUsername(String username) {
        return jdbc.sql(FIND_ACCOUNT + "WHERE u.username = :username")
                .param("username", username)
                .query(JdbcLoginAccountAdapter::readAccount);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<UserLoginResult> findById(long userId) {
        return jdbc.sql(FIND_ACCOUNT + "WHERE u.user_id = :userId")
                .param("userId", userId)
                .query(JdbcLoginAccountAdapter::readAccount)
                .map(account -> new UserLoginResult(
                        account.getId(), account.getUsername(), account.getRoles()));
    }

    private static Optional<LoginAccount> readAccount(ResultSet rows) throws SQLException {
        if (!rows.next()) {
            return Optional.empty();
        }

        long id = rows.getLong("user_id");
        String username = rows.getString("username");
        String passwordHash = rows.getString("password_hash");
        var roles = EnumSet.noneOf(UserRole.class);
        String firstAuthority = rows.getString("authority_title");
        if (firstAuthority != null) {
            roles.add(UserRole.valueOf(firstAuthority));
        }
        while (rows.next()) {
            roles.add(UserRole.valueOf(rows.getString("authority_title")));
        }

        return Optional.of(new LoginAccount(id, username, passwordHash, roles));
    }
}
