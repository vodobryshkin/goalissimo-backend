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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class TournamentStadiumsHttpTests {

    private static final String STADIUMS = "/api/v1/tournaments/{tournamentId}/stadiums";
    private static final String STADIUM = STADIUMS + "/{stadiumId}";
    private static final String WINDOWS = STADIUM + "/windows";
    private static final String DETAIL = "$.detail";
    private static final String WINDOW =
            """
            {"start":"2030-08-10T12:00:00+03:00","end":"2030-08-10T13:00:00+03:00"}
            """;

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final ObjectMapper json;

    @Autowired
    TournamentStadiumsHttpTests(MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer, ObjectMapper json) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.json = json;
    }

    @Test
    void attaches_lists_and_extends_stadium_availability_with_explicit_offsets() throws Exception {
        // Arrange
        long owner = organizer("venue-http-create");
        long tournamentId = tournament(owner);
        String auth = bearer(owner, UserRole.ROLE_ORGANIZER);
        String body =
                """
                {"title":"Арена HTTP","city":"Казань","address":"Парковая 12","windows":[
                   {"start":"2030-08-10T11:00:00+03:00","end":"2030-08-10T09:00:00Z"}]}
                """;

        // Act
        var created = mvc.perform(attach(tournamentId, auth, body));
        long stadiumId = stadiumId(created.andExpect(status().isOk()).andReturn());
        var added = mvc.perform(MockMvcRequestBuilders.post(WINDOWS, tournamentId, stadiumId)
                .header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON).content(WINDOW));
        var list = mvc.perform(MockMvcRequestBuilders.get(STADIUMS, tournamentId).header(HttpHeaders.AUTHORIZATION, auth));

        // Assert
        created.andExpect(jsonPath("$.windows[0].start").value("2030-08-10T08:00:00Z"));
        added.andExpect(status().isOk()).andExpect(jsonPath("$.windows.length()").value(2));
        list.andExpect(status().isOk()).andExpect(jsonPath("$[0].stadiumId").value(stadiumId))
                .andExpect(jsonPath("$[0].windows[1].start").value("2030-08-10T09:00:00Z"));
        assertThat(savedStadiums(tournamentId)).isEqualTo(1);
    }

    @Test
    void refuses_invalid_capacity_and_windows_without_attaching_the_stadium() throws Exception {
        long owner = organizer("venue-http-bad");
        long tournamentId = tournament(owner);
        String auth = bearer(owner, UserRole.ROLE_ORGANIZER);

        var badCapacity = mvc.perform(attach(tournamentId, auth,
                """
                {"title":"Трибуна","city":"Казань","address":"Парковая 5","capacity":-1}
                """));
        var badWindow = mvc.perform(attach(tournamentId, auth,
                """
                {"title":"Трибуна","city":"Казань","address":"Парковая 5","windows":[%s,
                   {"start":"2030-08-10T09:00:00Z","end":"2030-08-10T09:00:00Z"}]}
                """.formatted(WINDOW)));

        badCapacity.andExpect(status().isBadRequest()).andExpect(jsonPath(DETAIL).value("INVALID_STADIUM_CAPACITY"));
        badWindow.andExpect(status().isBadRequest()).andExpect(jsonPath(DETAIL).value("INVALID_STADIUM_WINDOW"));
        assertThat(savedStadiums(tournamentId)).isZero();
    }

    @Test
    void checks_role_and_ownership_before_appending_and_checks_the_stadium_link() throws Exception {
        long owner = organizer("venue-http-owner");
        long foreign = organizer("venue-http-foreign");
        long tournamentId = tournament(owner);
        String auth = bearer(owner, UserRole.ROLE_ORGANIZER);

        var anonymous = mvc.perform(MockMvcRequestBuilders.get(STADIUMS, tournamentId));
        var wrongRole = mvc.perform(MockMvcRequestBuilders.get(STADIUMS, tournamentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(owner, UserRole.ROLE_COACH)));
        var foreignWrite = mvc.perform(MockMvcRequestBuilders.post(WINDOWS, tournamentId, 1L)
                .header(HttpHeaders.AUTHORIZATION, bearer(foreign, UserRole.ROLE_ORGANIZER))
                .contentType(MediaType.APPLICATION_JSON).content(WINDOW));
        final var unlinked = mvc.perform(MockMvcRequestBuilders.post(WINDOWS, tournamentId, Long.MAX_VALUE)
                .header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON).content(WINDOW));

        anonymous.andExpect(status().isUnauthorized());
        wrongRole.andExpect(status().isForbidden());
        foreignWrite.andExpect(status().isForbidden());
        unlinked.andExpect(status().isNotFound()).andExpect(jsonPath(DETAIL).value("STADIUM_NOT_LINKED"));
        assertThat(savedStadiums(tournamentId)).isZero();
    }

    @Test
    void edits_stadium_details_without_removing_availability() throws Exception {
        // Arrange
        long owner = organizer("venue-http-update");
        long tournamentId = tournament(owner);
        String auth = bearer(owner, UserRole.ROLE_ORGANIZER);
        var attached = mvc.perform(attach(tournamentId, auth,
                """
                {"title":"Поле для обновления","city":"Казань","address":"Парковая 10","windows":[%s]}
                """.formatted(WINDOW))).andExpect(status().isOk()).andReturn();
        long stadiumId = stadiumId(attached);

        // Act
        var updated = mvc.perform(MockMvcRequestBuilders.put(STADIUM, tournamentId, stadiumId)
                .header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON).content(
                        """
                        {"title":"Центральное поле","city":"Казань","address":"Парковая 10","capacity":0}
                        """));

        // Assert
        updated.andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Центральное поле"))
                .andExpect(jsonPath("$.capacity").value(0)).andExpect(jsonPath("$.windows.length()").value(1));
        assertThat(savedStadiums(tournamentId)).isEqualTo(1);
    }

    private long organizer(String username) {
        long userId = jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", username).query(Long.class).single();
        jdbc.sql("INSERT INTO organizers (user_id) VALUES (:id)").param("id", userId).update();
        return userId;
    }

    private long tournament(long userId) {
        return jdbc.sql(
                """
                INSERT INTO tournaments (organizer_id, title, tournament_type, players_per_team, planned_team_count)
                SELECT organizer_id, 'Турнир на стадионе', 'CUP', 7, 8 FROM organizers WHERE user_id = :id
                RETURNING tournament_id
                """).param("id", userId).query(Long.class).single();
    }

    private long savedStadiums(long tournamentId) {
        return jdbc.sql("SELECT count(*) FROM tournament_stadiums WHERE tournament_id = :id")
                .param("id", tournamentId).query(Long.class).single();
    }

    private MockHttpServletRequestBuilder attach(long tournamentId, String auth, String body) {
        return MockMvcRequestBuilders.post(STADIUMS, tournamentId)
                .header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private long stadiumId(MvcResult result) {
        return json.readTree(result.getResponse().getContentAsByteArray()).path("stadiumId").asLong();
    }

    private String bearer(long userId, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(userId, "venue-http", Set.of(role)));
    }
}
