package ru.goalissimo.backend.users.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.goalissimo.backend.users.application.dto.LoginAccount;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.application.exception.InvalidLoginCredentials;
import ru.goalissimo.backend.users.application.port.out.LoadLoginAccountOutPort;
import ru.goalissimo.backend.users.application.port.out.PasswordVerifierOutPort;
import ru.goalissimo.backend.users.domain.model.UserRole;

@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class UserLoginUseCaseTest {

    private static final Long USER_ID = 41L;
    private static final String USERNAME = "captain";
    private static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = "stored-hash";
    private static final Set<UserRole> ROLES = Set.of(UserRole.ROLE_USER, UserRole.ROLE_ORGANIZER);

    private final LoadLoginAccountOutPort accounts = mock(LoadLoginAccountOutPort.class);
    private final PasswordVerifierOutPort verifier = mock(PasswordVerifierOutPort.class);
    private final UserLoginUseCase useCase = new UserLoginUseCase(accounts, verifier);

    @Test
    void returns_all_stored_roles_when_password_matches() {
        // Подготовка
        var account = new LoginAccount(USER_ID, USERNAME, PASSWORD_HASH, ROLES);
        when(accounts.findByUsername(USERNAME)).thenReturn(Optional.of(account));
        when(verifier.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);

        // Действие
        var result = useCase.login(USERNAME, PASSWORD);

        // Проверка
        assertThat(result).isEqualTo(new UserLoginResult(USER_ID, USERNAME, ROLES));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejects_wrong_password_and_unknown_username_with_the_same_error(boolean accountExists) {
        // Подготовка
        var account = new LoginAccount(USER_ID, USERNAME, PASSWORD_HASH, ROLES);
        when(accounts.findByUsername(USERNAME))
                .thenReturn(accountExists ? Optional.of(account) : Optional.empty());

        // Действие
        var failure = catchThrowable(() -> useCase.login(USERNAME, PASSWORD));

        // Проверка
        assertThat(failure).isExactlyInstanceOf(InvalidLoginCredentials.class)
                .hasMessage("INVALID_CREDENTIALS");
        verify(verifier).matches(PASSWORD, accountExists ? PASSWORD_HASH : null);
    }

    @Test
    void rejects_unknown_username_even_when_dummy_comparison_matches() {
        // Подготовка
        when(accounts.findByUsername(USERNAME)).thenReturn(Optional.empty());
        when(verifier.matches(PASSWORD, null)).thenReturn(true);

        // Действие
        var failure = catchThrowable(() -> useCase.login(USERNAME, PASSWORD));

        // Проверка
        assertThat(failure).isExactlyInstanceOf(InvalidLoginCredentials.class);
    }
}
