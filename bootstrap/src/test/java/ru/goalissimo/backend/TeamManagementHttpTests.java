package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TeamManagementHttpTests {

    private static final String TEAMS = "/api/v1/teams";
    private static final String COACHES = TEAMS + "/{teamId}/coaches/{coachUserId}";
    private static final String TEAM_PARAM = "team";
    private static final String ERROR_DETAIL = "$.detail";
    private static final String UNAVAILABLE_TEAM_BODY = "{\"title\":\"Недоступная команда\"}";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;

    @Autowired
    TeamManagementHttpTests(MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
    }

    @Test
    void creates_a_team_and_confirms_the_pending_coach_once() throws Exception {
        // Arrange
        String auth = bearer(organizer("setup-organizer"), UserRole.ROLE_ORGANIZER);
        long coachUserId = user("setup-coach");
        long coachId = coach(coachUserId);

        // Act
        var created = mvc.perform(MockMvcRequestBuilders.post(TEAMS).header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(
                        """
                        {"title":"Рассвет","description":"Юниоры","logoLink":"https://example.org/logo.png"}
                        """));
        created.andExpect(status().isCreated()).andExpect(jsonPath("$.title").value("Рассвет"));
        long teamId = jdbc.sql("SELECT team_id FROM teams WHERE title = 'Рассвет'").query(Long.class).single();
        jdbc.sql("INSERT INTO coach_team_requests (coach_id, team_id) VALUES (:coach, :team)")
                .param("coach", coachId).param(TEAM_PARAM, teamId).update();
        var confirmation = MockMvcRequestBuilders.put(COACHES, teamId, coachUserId)
                .header(HttpHeaders.AUTHORIZATION, auth);
        var first = mvc.perform(confirmation);
        var retry = mvc.perform(confirmation);

        // Assert
        created.andExpect(jsonPath("$.id").value(teamId)).andExpect(jsonPath("$.description").value("Юниоры"))
                .andExpect(jsonPath("$.logoLink").value("https://example.org/logo.png"));
        first.andExpect(status().isNoContent());
        retry.andExpect(status().isNoContent());
        assertThat(jdbc.sql("SELECT team_id FROM teams_coaches WHERE coach_id = :coach")
                .param("coach", coachId).query(Long.class).list()).containsExactly(teamId);
        assertThat(jdbc.sql("SELECT team_id FROM coach_team_requests WHERE coach_id = :coach")
                .param("coach", coachId).query(Long.class).optional()).isEmpty();
    }

    @Test
    void refuses_to_create_a_team_without_the_organizer_role_or_profile() throws Exception {
        long organizerId = organizer("setup-wrong-role");
        long userId = user("setup-no-profile");

        var forbidden = mvc.perform(MockMvcRequestBuilders.post(TEAMS)
                .header(HttpHeaders.AUTHORIZATION, bearer(organizerId, UserRole.ROLE_COACH))
                .contentType(MediaType.APPLICATION_JSON).content(UNAVAILABLE_TEAM_BODY));
        var noProfile = mvc.perform(MockMvcRequestBuilders.post(TEAMS)
                .header(HttpHeaders.AUTHORIZATION, bearer(userId, UserRole.ROLE_ORGANIZER))
                .contentType(MediaType.APPLICATION_JSON).content(UNAVAILABLE_TEAM_BODY));

        forbidden.andExpect(status().isForbidden());
        noProfile.andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_DETAIL).value("ORGANIZER_PROFILE_NOT_FOUND"));
        assertThat(jdbc.sql("SELECT count(*) FROM teams WHERE title = 'Недоступная команда'")
                .query(Long.class).single()).isZero();
    }

    @Test
    void validates_team_data_and_requires_a_coach_profile() throws Exception {
        String auth = bearer(organizer("setup-validation"), UserRole.ROLE_ORGANIZER);
        long teamId = team("Существующая команда");
        long userId = user("setup-ordinary-user");

        var invalidTitle = mvc.perform(MockMvcRequestBuilders.post(TEAMS).header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"  \"}"));
        var noCoach = mvc.perform(MockMvcRequestBuilders.put(COACHES, teamId, userId)
                .header(HttpHeaders.AUTHORIZATION, auth));

        invalidTitle.andExpect(status().isBadRequest()).andExpect(jsonPath(ERROR_DETAIL).value("INVALID_TEAM_REQUEST"));
        noCoach.andExpect(status().isNotFound()).andExpect(jsonPath(ERROR_DETAIL).value("COACH_NOT_FOUND"));
        assertThat(jdbc.sql("SELECT count(*) FROM teams_coaches WHERE team_id = :team")
                .param(TEAM_PARAM, teamId).query(Long.class).single()).isZero();
    }

    private long user(String username) {
        return jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", username).query(Long.class).single();
    }

    private long organizer(String username) {
        long id = user(username);
        jdbc.sql("INSERT INTO organizers (user_id) VALUES (:id)").param("id", id).update();
        return id;
    }

    private long coach(long userId) {
        return jdbc.sql(
                """
                INSERT INTO coaches (user_id, coach_qualification_level) VALUES (:id, 'C') RETURNING coach_id
                """).param("id", userId).query(Long.class).single();
    }

    private long team(String title) {
        return jdbc.sql("INSERT INTO teams (title) VALUES (:title) RETURNING team_id")
                .param("title", title).query(Long.class).single();
    }

    private String bearer(long id, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(id, "team-test", Set.of(role)));
    }
}
