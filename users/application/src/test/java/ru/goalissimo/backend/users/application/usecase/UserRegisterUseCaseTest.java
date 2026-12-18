package ru.goalissimo.backend.users.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.goalissimo.backend.users.application.dto.OrganizerRegistrationCommand;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;
import ru.goalissimo.backend.users.application.port.out.PasswordHasherOutPort;
import ru.goalissimo.backend.users.application.port.out.UserRegisterOutPort;
import ru.goalissimo.backend.users.domain.model.OrganizerProfile;
import ru.goalissimo.backend.users.domain.model.UserModel;
import ru.goalissimo.backend.users.domain.model.UserModel.Gender;
import ru.goalissimo.backend.users.domain.model.UserRole;

// Каждый сценарий проверяет результат и связанные с ним вызовы исходящих портов.
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class UserRegisterUseCaseTest {

    private static final String USERNAME = "captain";
    private static final String PASSWORD = "test-password";

    private final UserRegisterOutPort users = mock(UserRegisterOutPort.class);
    private final PasswordHasherOutPort hasher = mock(PasswordHasherOutPort.class);
    private final UserRegisterUseCase useCase = new UserRegisterUseCase(users, hasher);

    @Test
    void saves_account_with_hashed_password_and_returns_saved_identity() {
        String hash = "test-hash";
        UserModel newUser = UserModel.register(USERNAME, hash);
        UserModel savedUser = new UserModel(12L, USERNAME, null, null, hash, null, null, null);
        when(hasher.hash(PASSWORD)).thenReturn(hash);
        when(users.save(newUser, UserRole.ROLE_USER)).thenReturn(savedUser);

        var result = useCase.register(USERNAME, PASSWORD);

        assertThat(result.getId()).isEqualTo(12L);
        assertThat(result.getUsername()).isEqualTo(USERNAME);

        var order = inOrder(users, hasher);
        order.verify(users).existsByUsername(USERNAME);
        order.verify(hasher).hash(PASSWORD);
        order.verify(users).save(newUser, UserRole.ROLE_USER);
    }

    @Test
    void saves_organizer_profile_with_both_roles() {
        String hash = "organizer-hash";
        String fullName = "Организатор";
        String email = "organizer@example.test";
        OrganizerProfile profile = new OrganizerProfile(null, null);
        var command = new OrganizerRegistrationCommand(USERNAME, PASSWORD, fullName, email, Gender.FEMALE, profile);
        var newUser = new UserModel(null, USERNAME, fullName, Gender.FEMALE, hash, email, null, null);
        var savedUser = new UserModel(12L, USERNAME, fullName, Gender.FEMALE, hash, email, null, null);
        when(hasher.hash(PASSWORD)).thenReturn(hash);
        when(users.saveOrganizer(eq(newUser), anySet(), eq(profile))).thenReturn(savedUser);

        var result = useCase.registerOrganizer(command);

        verify(users).saveOrganizer(newUser, Set.of(UserRole.ROLE_USER, UserRole.ROLE_ORGANIZER), profile);
        assertThat(result.getId()).isEqualTo(savedUser.getId());
    }

    @Test
    void rejects_registration_when_username_is_taken() {
        when(users.existsByUsername(USERNAME)).thenReturn(true);

        assertThatThrownBy(() -> useCase.register(USERNAME, PASSWORD))
                .isInstanceOf(UserNameAlreadyExist.class);

        var order = inOrder(users);
        order.verify(users).existsByUsername(USERNAME);
        order.verifyNoMoreInteractions();
        verifyNoInteractions(hasher);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void rejects_missing_username_before_accessing_ports(String username) {
        assertThatThrownBy(() -> useCase.register(username, PASSWORD))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("USERNAME_REQUIRED");

        verifyNoInteractions(users, hasher);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void rejects_missing_password_before_accessing_ports(String password) {
        assertThatThrownBy(() -> useCase.register(USERNAME, password))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("PASSWORD_REQUIRED");

        verifyNoInteractions(users, hasher);
    }
}
