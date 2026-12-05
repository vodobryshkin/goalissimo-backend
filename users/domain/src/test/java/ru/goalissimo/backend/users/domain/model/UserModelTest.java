package ru.goalissimo.backend.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class UserModelTest {

    private static final String PASSWORD_HASH = "test-hash";

    @Test
    void creates_account_before_id_and_profile_are_assigned() {
        String username = "a".repeat(255);
        var user = UserModel.register(username, PASSWORD_HASH);

        assertThat(user).isEqualTo(
                new UserModel(null, username, null, null, PASSWORD_HASH, null, null, null)
        );
    }

    @Test
    void rejects_username_longer_than_the_storage_limit() {
        String username = "a".repeat(256);

        assertThatThrownBy(() -> UserModel.register(username, PASSWORD_HASH))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void rejects_missing_username(String username) {
        assertThatThrownBy(() -> UserModel.register(username, PASSWORD_HASH))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("USERNAME_REQUIRED");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void rejects_missing_password_hash(String passwordHash) {
        assertThatThrownBy(() -> UserModel.register("captain", passwordHash))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("PASSWORD_HASH_REQUIRED");
    }
}
