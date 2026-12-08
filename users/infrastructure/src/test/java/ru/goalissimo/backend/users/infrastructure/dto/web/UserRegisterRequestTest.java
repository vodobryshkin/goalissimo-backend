package ru.goalissimo.backend.users.infrastructure.dto.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UserRegisterRequestTest {

    @Test
    void leaves_password_out_of_diagnostic_text() {
        String password = "test-password";
        var request = new UserRegisterRequest("captain", password);

        assertThat(request.toString()).contains("captain").doesNotContain(password);
    }
}
