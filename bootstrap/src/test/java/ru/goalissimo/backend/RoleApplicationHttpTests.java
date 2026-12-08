package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.users.application.port.in.UserRegisterInPort;
import ru.goalissimo.backend.users.domain.model.UserRole;
import tools.jackson.databind.ObjectMapper;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class RoleApplicationHttpTests {

    private static final String APPLICATIONS = "/api/v1/users/role-applications";
    private static final String MINE = APPLICATIONS + "/mine";
    private static final String PENDING = APPLICATIONS + "/pending";
    private static final String ME = "/api/v1/auth/me";
    private static final String PASSWORD = "test-password";
    private static final String ID = "id";
    private static final String REFRESH_HEADER = "X-Refresh-Token";
    private static final String PLAYER_REQUEST =
            "{\"role\":\"ROLE_PLAYER\",\"player\":{\"heightMeters\":1.85}}";
    private static final String REMOVE_ORGANIZER =
            """
            DELETE FROM authorities USING users
            WHERE authorities.user_id = users.user_id AND users.username = :name
              AND authority_title = 'ROLE_ORGANIZER'
            """;

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final UserRegisterInPort registration;
    private final JdbcClient jdbc;
    private final ObjectMapper json;

    @Autowired
    RoleApplicationHttpTests(MockMvc mvc, UserRegisterInPort registration, JdbcClient jdbc, ObjectMapper json) {
        this.mvc = mvc;
        this.registration = registration;
        this.jdbc = jdbc;
        this.json = json;
    }

    @Test
    void approved_role_appears_after_refresh_and_keeps_the_previously_assigned_role() throws Exception {
        var applicant = login("http-role-applicant", UserRole.ROLE_REFEREE);
        var organizer = login("http-role-reviewer", UserRole.ROLE_ORGANIZER);
        long application = submit(bearer(applicant), PLAYER_REQUEST);
        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(applicant)))
                .andExpect(jsonPath("$.roles", containsInAnyOrder("ROLE_USER", "ROLE_REFEREE")));

        var decision = decide(application, bearer(organizer), true);
        String refreshBody = "{\"refreshToken\":\"%s\"}".formatted(applicant.getHeader(REFRESH_HEADER));
        var refreshed = mvc.perform(jsonPost("/api/v1/auth/refresh", refreshBody))
                .andExpect(status().isOk()).andReturn().getResponse();

        decision.andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        assertThat(bearer(refreshed)).startsWith("Bearer ");
        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(refreshed)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", containsInAnyOrder("ROLE_USER", "ROLE_REFEREE", "ROLE_PLAYER")));
        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(applicant)))
                .andExpect(jsonPath("$.roles", containsInAnyOrder("ROLE_USER", "ROLE_REFEREE")));
    }

    @Test
    void lists_own_applications_and_exposes_the_pending_queue_only_to_an_organizer() throws Exception {
        String first = bearer(login("http-role-first", UserRole.ROLE_USER));
        String second = bearer(login("http-role-second", UserRole.ROLE_USER));
        String organizer = bearer(login("http-role-queue-reviewer", UserRole.ROLE_ORGANIZER));
        long own = submit(first, PLAYER_REQUEST);
        long other = submit(second, PLAYER_REQUEST);
        decide(other, organizer, false).andExpect(status().isOk());

        var mine = mvc.perform(get(MINE).header(HttpHeaders.AUTHORIZATION, first));
        var queue = mvc.perform(get(PENDING).header(HttpHeaders.AUTHORIZATION, organizer));
        var denied = mvc.perform(get(PENDING).header(HttpHeaders.AUTHORIZATION, first));

        assertThat(denied.andReturn().getResponse().getStatus()).isEqualTo(403);
        mine.andExpect(status().isOk()).andExpect(jsonPath("$[*].id", containsInAnyOrder((int) own)));
        queue.andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + own + ")].profile.heightMeters").value(1.85))
                .andExpect(jsonPath("$[?(@.id == " + other + ")]").isEmpty());
    }

    @Test
    void forbids_review_by_an_applicant_or_an_organizer_whose_role_was_revoked() throws Exception {
        String applicant = bearer(login("http-role-self-reviewer", UserRole.ROLE_ORGANIZER));
        String other = bearer(login("http-role-revoked-reviewer", UserRole.ROLE_ORGANIZER));
        long application = submit(applicant, PLAYER_REQUEST);
        jdbc.sql(REMOVE_ORGANIZER).param("name", "http-role-revoked-reviewer").update();

        var self = decide(application, applicant, true);
        var revoked = decide(application, other, true);

        self.andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("SELF_REVIEW_FORBIDDEN"));
        assertThat(revoked.andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void rejects_missing_auth_invalid_profiles_and_duplicate_applications() throws Exception {
        String applicant = bearer(login("http-role-validation", UserRole.ROLE_USER));
        submit(applicant, PLAYER_REQUEST);

        var unauthenticated = mvc.perform(jsonPost(APPLICATIONS, PLAYER_REQUEST));
        var duplicate = mvc.perform(jsonPost(APPLICATIONS, PLAYER_REQUEST)
                .header(HttpHeaders.AUTHORIZATION, applicant));
        var invalid = mvc.perform(jsonPost(APPLICATIONS,
                "{\"role\":\"ROLE_PLAYER\",\"coach\":{\"teamId\":1,\"qualificationLevel\":\"A\"}}")
                .header(HttpHeaders.AUTHORIZATION, applicant));

        unauthenticated.andExpect(status().isUnauthorized());
        duplicate.andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("ROLE_APPLICATION_ALREADY_PENDING"));
        assertThat(invalid.andReturn().getResponse().getStatus()).isEqualTo(400);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void lists_coach_and_referee_profile_data_for_review(boolean coach) throws Exception {
        String applicant = bearer(login("http-profile-" + coach, UserRole.ROLE_USER));
        String organizer = bearer(login("http-profile-reviewer-" + coach, UserRole.ROLE_ORGANIZER));
        long team = jdbc.sql("INSERT INTO teams (title) VALUES ('HTTP team') RETURNING team_id")
                .query(Long.class).single();
        String payload = coach
                ? ("{\"role\":\"ROLE_COACH\",\"coach\":{\"teamId\":%d,\"qualificationLevel\":\"A\"}}")
                        .formatted(team)
                : "{\"role\":\"ROLE_REFEREE\",\"referee\":{\"qualificationLevel\":\"A\"}}";
        long id = submit(applicant, payload);

        var response = mvc.perform(get(PENDING).header(HttpHeaders.AUTHORIZATION, organizer))
                .andExpect(status().isOk()).andReturn().getResponse();

        List<String> qualifications = JsonPath.read(response.getContentAsString(),
                "$[?(@.id == " + id + ")].profile.qualificationLevel");
        assertThat(qualifications).containsExactly("A");
    }

    @Test
    void accepts_an_application_with_an_already_saved_profile() throws Exception {
        String applicant = bearer(login("http-role-existing-player", UserRole.ROLE_USER));
        jdbc.sql("INSERT INTO players (user_id) SELECT user_id FROM users WHERE username = :name")
                .param("name", "http-role-existing-player").update();
        long id = submit(applicant, "{\"role\":\"ROLE_PLAYER\"}");

        var response = mvc.perform(get(MINE).header(HttpHeaders.AUTHORIZATION, applicant))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].profile").doesNotExist())
                .andReturn().getResponse();

        var saved = json.readTree(response.getContentAsString()).get(0);
        assertThat(saved.get(ID).asLong()).isEqualTo(id);
    }

    @SuppressWarnings("PMD.SignatureDeclareThrowsException")
    private long submit(String bearer, String body) throws Exception {
        var response = mvc.perform(jsonPost(APPLICATIONS, body).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse();
        return json.readTree(response.getContentAsString()).get(ID).asLong();
    }

    @SuppressWarnings("PMD.SignatureDeclareThrowsException")
    private ResultActions decide(long id, String bearer, boolean approved) throws Exception {
        return mvc.perform(jsonPost(APPLICATIONS + "/" + id + "/decision",
                "{\"approved\":%s}".formatted(approved)).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    @SuppressWarnings("PMD.SignatureDeclareThrowsException")
    private MockHttpServletResponse login(String username, UserRole role) throws Exception {
        long id = registration.register(username, PASSWORD).getId();
        if (role != UserRole.ROLE_USER) {
            jdbc.sql("INSERT INTO authorities (user_id, authority_title) VALUES (:id, :role)")
                    .param(ID, id).param("role", role.name()).update();
        }
        String body = "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, PASSWORD);
        return mvc.perform(jsonPost("/api/v1/auth/login", body))
                .andExpect(status().isOk()).andReturn().getResponse();
    }

    private MockHttpServletRequestBuilder jsonPost(String path, String body) {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String bearer(MockHttpServletResponse response) {
        return response.getHeader(HttpHeaders.AUTHORIZATION);
    }
}
