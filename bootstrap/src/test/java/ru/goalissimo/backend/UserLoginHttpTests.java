package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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
    private static final String REFRESH = "/api/v1/auth/refresh";
    private static final String LOGOUT = "/api/v1/auth/logout";
    private static final String REFRESH_HEADER = "X-Refresh-Token";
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

    @Test
    void logout_revokes_only_the_current_refresh_session_and_preserves_unexpired_access() throws Exception {
        String username = "jwt-logout-two-sessions";
        registration.register(username, PASSWORD);
        var first = loginSession(username).getResponse();
        String access = first.getHeader(HttpHeaders.AUTHORIZATION);
        String refresh = first.getHeader(REFRESH_HEADER);
        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, access)).andExpect(status().isOk());
        final String otherRefresh = loginSession(username).getResponse().getHeader(REFRESH_HEADER);

        var logout = mvc.perform(sessionRequest(LOGOUT, refresh)).andReturn().getResponse();

        assertThat(logout.getStatus()).isEqualTo(HttpStatus.NO_CONTENT.value());
        mvc.perform(sessionRequest(REFRESH, refresh)).andExpect(status().isUnauthorized());
        mvc.perform(sessionRequest(REFRESH, otherRefresh)).andExpect(status().isOk());
        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, access)).andExpect(status().isOk());
    }

    @Test
    void refresh_rotates_the_secret_and_reloads_roles_and_replay_revokes_the_session() throws Exception {
        String username = "jwt-refresh-roles";
        Long userId = registration.register(username, PASSWORD).getId();
        String refresh = loginSession(username).getResponse().getHeader(REFRESH_HEADER);
        insertAuthority(userId, UserRole.ROLE_COACH);

        var updated = mvc.perform(sessionRequest(REFRESH, refresh));

        var response = updated.andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("ROLE_COACH"))
                .andExpect(header().exists(HttpHeaders.AUTHORIZATION))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().exists(REFRESH_HEADER)).andReturn().getResponse();
        assertThat(response.getHeader(REFRESH_HEADER)).isNotEqualTo(refresh);
        mvc.perform(sessionRequest(REFRESH, refresh)).andExpect(status().isUnauthorized());
        mvc.perform(sessionRequest(REFRESH, response.getHeader(REFRESH_HEADER)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejects_refresh_after_the_session_expiration() throws Exception {
        String username = "jwt-expired-session";
        Long userId = registration.register(username, PASSWORD).getId();
        String refresh = loginSession(username).getResponse().getHeader(REFRESH_HEADER);
        jdbc.sql("UPDATE user_sessions SET expires_at = now() - interval '1 second' WHERE user_id = :userId")
                .param("userId", userId).update();

        var response = mvc.perform(sessionRequest(REFRESH, refresh))
                .andExpect(jsonPath("$.detail").value("INVALID_REFRESH_TOKEN"))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
    }

    @Test
    void only_one_simultaneous_request_can_rotate_the_same_refresh_token() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            String username = "jwt-concurrent-refresh";
            registration.register(username, PASSWORD);
            String refresh = loginSession(username).getResponse().getHeader(REFRESH_HEADER);
            var start = new CyclicBarrier(2);
            Callable<Integer> rotate = () -> {
                start.await(10, TimeUnit.SECONDS);
                return mvc.perform(sessionRequest(REFRESH, refresh)).andReturn().getResponse().getStatus();
            };

            var first = executor.submit(rotate);
            var second = executor.submit(rotate);

            assertThat(new Integer[] {first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(HttpStatus.OK.value(), HttpStatus.UNAUTHORIZED.value());
        }
    }

    @Test
    void rejects_a_malformed_session_request() throws Exception {
        var request = post(LOGOUT).contentType(MediaType.APPLICATION_JSON).content("{}");

        var response = mvc.perform(request)
                .andExpect(jsonPath("$.detail").value("INVALID_SESSION_REQUEST"))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    private MockHttpServletRequestBuilder loginRequest(String username, String password) {
        String body = "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password);
        return post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @SuppressWarnings("PMD.SignatureDeclareThrowsException")
    private MvcResult loginSession(String username) throws Exception {
        return mvc.perform(loginRequest(username, PASSWORD))
                .andExpect(status().isOk())
                .andExpect(header().exists(REFRESH_HEADER))
                .andReturn();
    }

    private MockHttpServletRequestBuilder sessionRequest(String path, String token) {
        return post(path).contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(token));
    }

    private void insertAuthority(Long userId, UserRole role) {
        jdbc.sql("INSERT INTO authorities (user_id, authority_title) VALUES (:userId, :role)")
                .param("userId", userId)
                .param("role", role.name())
                .update();
    }
}
