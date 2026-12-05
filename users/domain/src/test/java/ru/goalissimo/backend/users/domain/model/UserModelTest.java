package ru.goalissimo.backend.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class UserModelTest {

    @Test
    void creates_account_before_id_and_profile_are_assigned() {
        var user = UserModel.register("captain", "test-hash");

        assertThat(user).isEqualTo(
                new UserModel(null, "captain", null, null, "test-hash", null, null, null)
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void rejects_missing_username(String username) {
        assertThatThrownBy(() -> UserModel.register(username, "test-hash"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Логин обязателен");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void rejects_missing_password_hash(String passwordHash) {
        assertThatThrownBy(() -> UserModel.register("captain", passwordHash))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Хеш пароля обязателен");
    }
}
