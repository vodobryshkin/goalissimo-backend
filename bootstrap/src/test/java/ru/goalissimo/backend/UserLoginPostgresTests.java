package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.application.exception.InvalidLoginCredentials;
import ru.goalissimo.backend.users.application.port.in.UserLoginInPort;
import ru.goalissimo.backend.users.application.port.in.UserRegisterInPort;
import ru.goalissimo.backend.users.domain.model.UserRole;

@Testcontainers
@SpringBootTest
class UserLoginPostgresTests {

    private static final String PASSWORD = "test-password";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final UserLoginInPort login;
    private final UserRegisterInPort registration;
    private final JdbcClient jdbc;

    @Autowired
    UserLoginPostgresTests(UserLoginInPort login, UserRegisterInPort registration, JdbcClient jdbc) {
        this.login = login;
        this.registration = registration;
        this.jdbc = jdbc;
    }

    @Test
    void verifies_registered_password_and_returns_roles_from_postgresql() {
        String username = "login-with-roles";
        Long userId = registration.register(username, PASSWORD).getId();
        jdbc.sql("INSERT INTO authorities (user_id, authority_title) VALUES (:userId, :role)")
                .param("userId", userId)
                .param("role", UserRole.ROLE_COACH.name())
                .update();

        var result = login.login(username, PASSWORD);

        assertThat(result).isEqualTo(
                new UserLoginResult(userId, username, Set.of(UserRole.ROLE_USER, UserRole.ROLE_COACH))
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejects_unknown_username_and_wrong_password_with_the_same_code(boolean accountExists) {
        String username = accountExists ? "login-with-wrong-password" : "login-unknown";
        if (accountExists) {
            registration.register(username, PASSWORD);
        }

        var failure = catchThrowable(() -> login.login(username, "wrong-password"));

        assertThat(failure).isExactlyInstanceOf(InvalidLoginCredentials.class)
                .hasMessage("INVALID_CREDENTIALS");
    }

    @Test
    void preserves_empty_authorities_without_granting_a_default_role() {
        String username = "login-without-roles";
        Long userId = registration.register(username, PASSWORD).getId();
        jdbc.sql("DELETE FROM authorities WHERE user_id = :userId")
                .param("userId", userId)
                .update();

        var result = login.login(username, PASSWORD);

        assertThat(result).isEqualTo(new UserLoginResult(userId, username, Set.of()));
    }
}
