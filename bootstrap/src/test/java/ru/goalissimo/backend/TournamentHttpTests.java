package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.data.repository.support.Repositories;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TeamEntity;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TournamentEntity;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;
import tools.jackson.databind.ObjectMapper;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class TournamentHttpTests {

    private static final String PATH = "/api/v1/tournaments";
    private static final String CUP =
            """
            {"title":"Кубок", "playersPerTeam":7, "plannedTeamCount":16, "format":"CUP"}
            """;
    private static final String GROUP_CUP =
            """
            {"title":"Весенний кубок", "description":"Любительский турнир", "playersPerTeam":7,
             "plannedTeamCount":16, "format":"CUP_WITH_GROUP_STAGE", "groupCount":4, "startDate":"2027-04-10"}
            """;

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final ObjectMapper json;

    @Autowired
    TournamentHttpTests(MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer, ObjectMapper json) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.json = json;
    }

    @ParameterizedTest
    @ValueSource(classes = {TournamentEntity.class, TeamEntity.class})
    void registers_a_jpa_repository_for_creation(Class<?> entityType, @Autowired ApplicationContext context) {
        var repositories = new Repositories(context);

        assertThat(repositories.hasRepositoryFor(entityType)).isTrue();
    }

    @Test
    void creates_a_group_stage_cup_with_the_authenticated_organizer_and_saves_its_parameters() throws Exception {
        long user = user("tournament-group-stage");
        long organizer = organizer(user);
        String token = bearer(user, UserRole.ROLE_ORGANIZER);

        var result = mvc.perform(request(GROUP_CUP).header(HttpHeaders.AUTHORIZATION, token));

        var response = result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Весенний кубок"))
                .andExpect(jsonPath("$.description").value("Любительский турнир"))
                .andExpect(jsonPath("$.format").value("CUP_WITH_GROUP_STAGE"))
                .andExpect(jsonPath("$.playersPerTeam").value(7))
                .andExpect(jsonPath("$.plannedTeamCount").value(16))
                .andExpect(jsonPath("$.groupCount").value(4))
                .andExpect(jsonPath("$.startDate").value("2027-04-10"))
                .andReturn().getResponse();
        long id = json.readTree(response.getContentAsString()).path("id").asLong();
        var saved = jdbc.sql(
                """
                SELECT organizer_id, title, description, tournament_type, players_per_team,
                       planned_team_count, groups_per_tournament, start_date::text AS start_date
                FROM tournaments WHERE tournament_id = :id
                """).param("id", id).query().singleRow();
        assertThat(saved).containsEntry("organizer_id", organizer)
                .containsEntry("title", "Весенний кубок").containsEntry("description", "Любительский турнир")
                .containsEntry("tournament_type", "CUP_WITH_GROUP_STAGE").containsEntry("players_per_team", 7)
                .containsEntry("planned_team_count", 16).containsEntry("groups_per_tournament", 4)
                .containsEntry("start_date", "2027-04-10");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUP", "CHAMPIONSHIP"})
    void creates_formats_without_groups_with_optional_fields_omitted(String format) throws Exception {
        long user = user("tournament-" + format);
        long organizer = organizer(user);
        String body = CUP.replace("\"CUP\"", "\"" + format + "\"");

        var result = mvc.perform(request(body).header(HttpHeaders.AUTHORIZATION, bearer(user, UserRole.ROLE_ORGANIZER)));

        result.andExpect(status().isCreated()).andExpect(jsonPath("$.format").value(format))
                .andExpect(jsonPath("$.groupCount").doesNotExist())
                .andExpect(jsonPath("$.startDate").doesNotExist())
                .andExpect(jsonPath("$.description").doesNotExist());
        var saved = jdbc.sql(
                """
                SELECT groups_per_tournament, description, start_date FROM tournaments WHERE organizer_id = :id
                """).param("id", organizer).query().singleRow();
        assertThat(saved).containsEntry("groups_per_tournament", null)
                .containsEntry("description", null).containsEntry("start_date", null);
    }

    @ParameterizedTest
    @CsvSource({
        "{\"format\":\"CUP_WITH_GROUP_STAGE\"}, INVALID_GROUP_COUNT",
        "{\"groupCount\":4}, GROUP_COUNT_NOT_ALLOWED",
        "{\"plannedTeamCount\":0}, INVALID_PLANNED_TEAM_COUNT",
        "{\"plannedTeamCount\":null}, INVALID_TOURNAMENT_REQUEST",
        "{\"format\":\"LEAGUE\"}, INVALID_TOURNAMENT_REQUEST"
    })
    void rejects_invalid_parameters_without_saving(String overrides, String error) throws Exception {
        long user = user("tournament-invalid-" + error + overrides.length());
        long organizer = organizer(user);
        var body = json.readTree(CUP).asObject();
        json.readTree(overrides).properties().forEach(field -> body.set(field.getKey(), field.getValue()));

        var result = mvc.perform(request(body.toString())
                .header(HttpHeaders.AUTHORIZATION, bearer(user, UserRole.ROLE_ORGANIZER)));

        result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(error));
        assertThat(savedCount(organizer)).isZero();
    }

    @Test
    void rejects_requests_without_an_access_token() throws Exception {
        var result = mvc.perform(request(CUP));

        var response = result.andExpect(status().isUnauthorized()).andReturn().getResponse();
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer");
    }

    @Test
    void rejects_a_user_with_an_organizer_profile_but_without_the_role() throws Exception {
        long user = user("tournament-no-role");
        long organizer = organizer(user);

        var result = mvc.perform(request(CUP).header(HttpHeaders.AUTHORIZATION, bearer(user, UserRole.ROLE_USER)));

        result.andExpect(status().isForbidden());
        assertThat(savedCount(organizer)).isZero();
    }

    @Test
    void rejects_an_organizer_role_without_a_profile() throws Exception {
        long user = user("tournament-no-profile");

        var result = mvc.perform(request(CUP).header(HttpHeaders.AUTHORIZATION, bearer(user, UserRole.ROLE_ORGANIZER)));

        var response = result.andExpect(jsonPath("$.detail").value("ORGANIZER_PROFILE_NOT_FOUND"))
                .andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    private long savedCount(long organizerId) {
        return jdbc.sql("SELECT count(*) FROM tournaments WHERE organizer_id = :id")
                .param("id", organizerId).query(Long.class).single();
    }

    private long user(String username) {
        return jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", username).query(Long.class).single();
    }

    private long organizer(long userId) {
        return jdbc.sql("INSERT INTO organizers (user_id) VALUES (:id) RETURNING organizer_id")
                .param("id", userId).query(Long.class).single();
    }

    private String bearer(long userId, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(userId, "tournament-test", Set.of(role)));
    }

    private MockHttpServletRequestBuilder request(String body) {
        return post(PATH).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
