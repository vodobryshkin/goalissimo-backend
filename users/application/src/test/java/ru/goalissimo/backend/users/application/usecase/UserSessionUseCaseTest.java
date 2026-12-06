package ru.goalissimo.backend.users.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.application.exception.InvalidRefreshToken;
import ru.goalissimo.backend.users.application.port.out.LoadSessionUserOutPort;
import ru.goalissimo.backend.users.application.port.out.UserSessionOutPort;
import ru.goalissimo.backend.users.domain.model.UserRole;

class UserSessionUseCaseTest {

    private static final UserLoginResult USER = new UserLoginResult(41L, "captain", Set.of(UserRole.ROLE_USER));
    private static final String REFRESH_TOKEN = "test-refresh-token";

    private final UserSessionOutPort sessions = mock(UserSessionOutPort.class);
    private final LoadSessionUserOutPort users = mock(LoadSessionUserOutPort.class);
    private final UserSessionUseCase useCase = new UserSessionUseCase(sessions, users);

    @Test
    void stores_a_hash_when_opening_a_session() {
        var user = USER;

        useCase.open(user);

        verify(sessions).create(eq(user.getId()), matches("[a-f0-9]{64}"), any(Instant.class));
    }

    @Test
    void refresh_uses_the_current_profile_from_the_account_port() {
        when(sessions.rotate(anyString(), anyString(), any(Instant.class))).thenReturn(Optional.of(USER.getId()));
        when(users.findById(USER.getId())).thenReturn(Optional.of(USER));

        var session = useCase.refresh(REFRESH_TOKEN);

        assertThat(session.getUser()).isEqualTo(USER);
    }

    @Test
    void rejects_refresh_for_a_deleted_account() {
        when(sessions.rotate(anyString(), anyString(), any(Instant.class))).thenReturn(Optional.of(USER.getId()));
        when(users.findById(USER.getId())).thenReturn(Optional.empty());

        var failure = catchThrowable(() -> useCase.refresh(REFRESH_TOKEN));

        assertThat(failure).isInstanceOf(InvalidRefreshToken.class).hasMessage("INVALID_REFRESH_TOKEN");
    }

    @Test
    void rejects_logout_for_an_unknown_token() {
        when(sessions.revoke(anyString(), any(Instant.class))).thenReturn(false);

        var failure = catchThrowable(() -> useCase.logout(REFRESH_TOKEN));

        assertThat(failure).isInstanceOf(InvalidRefreshToken.class).hasMessage("INVALID_REFRESH_TOKEN");
    }
}
