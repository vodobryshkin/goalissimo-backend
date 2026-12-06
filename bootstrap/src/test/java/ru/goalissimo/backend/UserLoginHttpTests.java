package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.users.application.port.in.UserRegisterInPort;
import ru.goalissimo.backend.users.domain.model.UserRole;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class UserLoginHttpTests {

    private static final String LOGIN = "/api/v1/auth/login";
    private static final String ME = "/api/v1/auth/me";
    private static final String PASSWORD = "test-password";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final UserRegisterInPort registration;
    private final JdbcClient jdbc;

    @Autowired
    UserLoginHttpTests(MockMvc mvc, UserRegisterInPort registration, JdbcClient jdbc) {
        this.mvc = mvc;
        this.registration = registration;
        this.jdbc = jdbc;
    }

    @Test
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    void login_returns_bearer_with_stored_roles_and_allows_profile_access() throws Exception {
        String username = "jwt-coach";
        Long userId = registration.register(username, PASSWORD).getId();
        insertAuthority(userId, UserRole.ROLE_COACH);

        MvcResult login = mvc.perform(loginRequest(username, PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(header().exists(HttpHeaders.AUTHORIZATION))
                .andReturn();

        String bearer = login.getResponse().getHeader(HttpHeaders.AUTHORIZATION);
        assertThat(bearer).startsWith("Bearer ");
        assertThat(login.getRequest().getSession(false)).isNull();
        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_COACH"))
                .andExpect(jsonPath("$.roles[1]").value("ROLE_USER"))
                .andExpect(jsonPath("$.roles.length()").value(2));
    }

    @Test
    void wrong_password_and_unknown_username_have_identical_responses() throws Exception {
        String username = "jwt-wrong-password";
        registration.register(username, PASSWORD);

        MvcResult wrong = mvc.perform(loginRequest(username, "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.AUTHORIZATION))
                .andReturn();
        MvcResult unknown = mvc.perform(loginRequest("jwt-unknown-username", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.AUTHORIZATION))
                .andReturn();

        assertThat(wrong.getResponse().getContentAsString())
                .isEqualTo(unknown.getResponse().getContentAsString())
                .contains("INVALID_CREDENTIALS");
    }

    @Test
    void denies_profile_access_with_a_valid_token_without_the_required_role() throws Exception {
        String username = "jwt-without-base-role";
        Long userId = registration.register(username, PASSWORD).getId();
        jdbc.sql("DELETE FROM authorities WHERE user_id = :userId").param("userId", userId).update();
        insertAuthority(userId, UserRole.ROLE_COACH);
        String bearer = mvc.perform(loginRequest(username, PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.AUTHORIZATION);

        var response = mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void rejects_a_token_with_a_changed_signature() throws Exception {
        String username = "jwt-bad-signature";
        registration.register(username, PASSWORD);
        String bearer = mvc.perform(loginRequest(username, PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.AUTHORIZATION);
        int signatureStart = bearer.lastIndexOf('.') + 1;
        char replacement = bearer.charAt(signatureStart) == 'A' ? 'B' : 'A';
        String changedBearer =
                bearer.substring(0, signatureStart) + replacement + bearer.substring(signatureStart + 1);

        var response = mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, changedBearer))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void rejects_an_incomplete_login_request() throws Exception {
        var request = post(LOGIN).contentType(MediaType.APPLICATION_JSON).content("{}");

        var response = mvc.perform(request).andExpect(status().isBadRequest()).andReturn();

        assertThat(response.getResponse().getContentAsString()).contains("INVALID_LOGIN_REQUEST");
    }

    @Test
    void requires_bearer_on_a_protected_request() throws Exception {
        var request = get(ME);

        var response = mvc.perform(request).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(401);
    }

    private MockHttpServletRequestBuilder loginRequest(String username, String password) {
        String body = "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password);
        return post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private void insertAuthority(Long userId, UserRole role) {
        jdbc.sql("INSERT INTO authorities (user_id, authority_title) VALUES (:userId, :role)")
                .param("userId", userId)
                .param("role", role.name())
                .update();
    }
}
