package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;
import ru.goalissimo.backend.users.application.port.out.UserRegisterOutPort;
import ru.goalissimo.backend.users.domain.model.UserModel;
import ru.goalissimo.backend.users.domain.model.UserModel.Gender;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Тесты запуска приложения Goalissimo.
 */
@Testcontainers
@SpringBootTest(useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@AutoConfigureMockMvc
class GoalissimoApplicationTests {

    private static final String AUTHORITY_TITLE = "authority_title";
    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String REGISTER_URL = "/api/v1/users/register";
    private static final String ME_URL = "/api/v1/auth/me";
    private static final String PASSWORD = "test-password";

    /**
     * Отдельная база данных для тестов.
     */
    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final UserRegisterOutPort users;

    @Autowired
    GoalissimoApplicationTests(MockMvc mvc, JdbcClient jdbc, UserRegisterOutPort users) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.users = users;
    }

    /**
     * Проверяет успешную загрузку контекста приложения.
     *
     * @param context контекст приложения
     */
    @Test
    void contextLoads(ConfigurableApplicationContext context) {
        assertThat(context.isActive())
                .as("После запуска приложения Spring-контекст должен быть активен")
                .isTrue();
    }

    @Test
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    void registration_returns_identity_and_persists_argon2id_hash() throws Exception {
        String username = "captain";

        mvc.perform(registrationRequest(username, PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String hash = passwordHash(username);
        assertThat(hash).startsWith("$argon2id$").isNotEqualTo(PASSWORD);
        assertThat(Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8().matches(PASSWORD, hash))
                .isTrue();
    }

    @Test
    void registration_assigns_only_the_server_selected_role() throws Exception {
        String body = "{\"username\":\"striker\",\"password\":\"test-password\",\"role\":\"ADMIN\"}";
        mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        var roles = jdbc.sql(
                    """
                    select a.authority_title
                    from authorities a join users u on u.user_id = a.user_id
                    where u.username = 'striker'
                    """)
                .query(String.class)
                .list();

        assertThat(roles).containsExactly(UserRole.ROLE_USER.name());
    }

    @Test
    void basic_registration_grants_only_user_role_and_cannot_create_tournament() throws Exception {
        String username = "basic-tournament-user";
        mvc.perform(registrationRequest(username, PASSWORD)).andExpect(status().isCreated());

        String bearer = login(username);
        var profile = mvc.perform(get(ME_URL).header(AUTHORIZATION_HEADER, bearer));
        var tournament = mvc.perform(tournamentRequest(bearer));

        profile.andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value(UserRole.ROLE_USER.name()))
                .andExpect(jsonPath("$.roles.length()").value(1));
        assertThat(tournament.andReturn().getResponse().getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
    }

    @Test
    void player_registration_saves_account_and_profile() throws Exception {
        String body =
                """
                {
                  "username":"new-player", "password":"test-password", "fullName":"Новый Игрок",
                  "email":"player@example.test", "gender":"MALE", "requestedRole":"PLAYER",
                  "player":{"heightMeters":1.82,"weightKilograms":76.5,"handedness":"LEFT"}
                }
                """;
        mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        var profile = jdbc.sql(
                    """
                    select u.full_name, u.gender, u.email, cast(p.height_meters as text) as height_meters,
                           cast(p.weight_kilograms as text) as weight_kilograms,
                           p.handedness, a.authority_title
                    from users u join players p on p.user_id = u.user_id
                    join authorities a on a.user_id = u.user_id
                    where u.username = 'new-player'
                    """)
                .query().singleRow();

        assertThat(profile).containsEntry("full_name", "Новый Игрок")
                .containsEntry("gender", "male")
                .containsEntry("email", "player@example.test")
                .containsEntry("height_meters", "1.82")
                .containsEntry("weight_kilograms", "76.5")
                .containsEntry("handedness", "LEFT")
                .containsEntry(AUTHORITY_TITLE, UserRole.ROLE_USER.name());
    }

    @Test
    void player_registration_rejects_duplicate_email() throws Exception {
        String body =
                """
                {"username":"%s","password":"test-password","fullName":"Игрок",
                 "email":"duplicate-player@example.test","gender":"MALE","requestedRole":"PLAYER","player":{}}
                """;
        mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted("first-player")))
                .andExpect(status().isCreated());

        String response = mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted("second-player")))
                .andExpect(status().isConflict())
                .andReturn().getResponse().getContentAsString();

        assertThat(response).contains("EMAIL_ALREADY_EXISTS");
    }

    @Test
    void player_registration_rejects_missing_profile() throws Exception {
        String body = "{\"username\":\"invalid-player\",\"password\":\"test-password\","
                + "\"requestedRole\":\"PLAYER\"}";
        var response = mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void coach_registration_saves_profile_and_requested_team_without_activating_membership() throws Exception {
        Long teamId = jdbc.sql("insert into teams (title) values ('Новая команда') returning team_id")
                .query(Long.class).single();
        mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(coachRequest("new-coach", teamId)))
                .andExpect(status().isCreated());

        var coach = jdbc.sql(
                    """
                    select c.coach_qualification_level, cast(c.coaches_since as text) as coaches_since,
                           r.team_id, a.authority_title, tc.team_id as active_team_id
                    from users u join coaches c on c.user_id = u.user_id
                    join coach_team_requests r on r.coach_id = c.coach_id
                    join authorities a on a.user_id = u.user_id
                    left join teams_coaches tc on tc.coach_id = c.coach_id
                    where u.username = 'new-coach'
                    """)
                .query().singleRow();

        assertThat(coach).containsEntry("coach_qualification_level", "UEFA_C")
                .containsEntry("coaches_since", "2020-02-01")
                .containsEntry("team_id", teamId)
                .containsEntry(AUTHORITY_TITLE, UserRole.ROLE_USER.name())
                .containsEntry("active_team_id", null);
    }

    @Test
    void coach_registration_returns_not_found_for_unknown_team_and_rolls_back_account() throws Exception {
        String body = coachRequest("unknown-team-coach", Long.MAX_VALUE);
        mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("TEAM_NOT_FOUND"));

        Integer accounts = jdbc.sql("select count(*) from users where username = 'unknown-team-coach'")
                .query(Integer.class).single();
        assertThat(accounts).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        ",\"coach\":{\"qualificationLevel\":\"UEFA_C\"}",
        ",\"coach\":{\"qualificationLevel\":\"UEFA_C\",\"teamId\":0}",
        ",\"coach\":{\"teamId\":1}",
        ",\"coach\":{\"teamId\":1,\"qualificationLevel\":\"UEFA_C\"},\"player\":{}"
    })
    void coach_registration_rejects_invalid_or_mixed_profile(String profile) throws Exception {
        String body =
                """
                {"username":"invalid-coach","password":"test-password","fullName":"Тренер",
                 "email":"invalid-coach@example.test","gender":"MALE","requestedRole":"COACH"%s}
                """.formatted(profile);
        var response = mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void referee_registration_saves_profile_with_basic_authority() throws Exception {
        String body =
                """
                {
                  "username":"new-referee", "password":"test-password", "fullName":"Новый Судья",
                  "email":"referee@example.test", "gender":"FEMALE", "requestedRole":"REFEREE",
                  "referee":{"qualificationLevel":"REGIONAL","refereeSince":"2021-05-10"}
                }
                """;
        mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("new-referee"));

        var referee = jdbc.sql(
                    """
                    select r.referee_qualification_level, cast(r.referee_since as text) as referee_since,
                           a.authority_title
                    from users u join referees r on r.user_id = u.user_id
                    join authorities a on a.user_id = u.user_id
                    where u.username = 'new-referee'
                    """)
                .query().singleRow();

        assertThat(referee).containsEntry("referee_qualification_level", "REGIONAL")
                .containsEntry("referee_since", "2021-05-10")
                .containsEntry(AUTHORITY_TITLE, UserRole.ROLE_USER.name());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        ",\"referee\":{}",
        ",\"referee\":{\"qualificationLevel\":\"REGIONAL\"},\"player\":{}",
        ",\"referee\":{\"qualificationLevel\":\"REGIONAL\"},\"coach\":{}"
    })
    void referee_registration_rejects_invalid_or_mixed_profile(String profile) throws Exception {
        String body =
                """
                {"username":"invalid-referee","password":"test-password","fullName":"Судья",
                 "email":"invalid-referee@example.test","gender":"MALE","requestedRole":"REFEREE"%s}
                """.formatted(profile);
        var response = mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void organizer_registration_saves_profile_and_grants_tournament_creation_access() throws Exception {
        // Arrange
        String username = "new-organizer";
        String body =
                """
                {
                  "username":"%s", "password":"test-password", "fullName":"Новый Организатор",
                  "email":"account-organizer@example.test", "gender":"FEMALE", "requestedRole":"ORGANIZER",
                  "organizer":{"contactEmail":"events@example.test","contactPhone":"+7 900 000 00 00"}
                }
                """.formatted(username);

        // Act
        mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username));
        String bearer = login(username);
        var profile = mvc.perform(get(ME_URL).header(AUTHORIZATION_HEADER, bearer));
        var tournament = mvc.perform(tournamentRequest(bearer));

        // Assert
        profile.andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value(UserRole.ROLE_ORGANIZER.name()))
                .andExpect(jsonPath("$.roles[1]").value(UserRole.ROLE_USER.name()))
                .andExpect(jsonPath("$.roles.length()").value(2));
        tournament.andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber());
        var organizer = jdbc.sql(
                    """
                    select o.contact_email, o.contact_phone
                    from users u join organizers o on o.user_id = u.user_id
                    where u.username = :username
                    """)
                .param("username", username)
                .query().singleRow();
        assertThat(organizer).containsEntry("contact_email", "events@example.test")
                .containsEntry("contact_phone", "+7 900 000 00 00");
    }

    @Test
    void organizer_registration_accepts_missing_contacts() throws Exception {
        String body =
                """
                {"username":"organizer-no-contacts","password":"test-password","fullName":"Организатор",
                 "email":"organizer-no-contacts@example.test","gender":"MALE",
                 "requestedRole":"ORGANIZER","organizer":{}}
                """;
        mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        var contacts = jdbc.sql(
                    """
                    select o.contact_email, o.contact_phone
                    from users u join organizers o on o.user_id = u.user_id
                    where u.username = 'organizer-no-contacts'
                    """)
                .query().singleRow();

        assertThat(contacts).containsEntry("contact_email", null).containsEntry("contact_phone", null);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        ",\"organizer\":{\"contactEmail\":\"invalid-email\"}",
        ",\"organizer\":{},\"referee\":{\"qualificationLevel\":\"REGIONAL\"}"
    })
    void organizer_registration_rejects_invalid_or_mixed_profile(String profile) throws Exception {
        String body =
                """
                {"username":"invalid-organizer","password":"test-password","fullName":"Организатор",
                 "email":"invalid-organizer@example.test","gender":"MALE","requestedRole":"ORGANIZER"%s}
                """.formatted(profile);
        var response = mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void duplicate_registration_returns_conflict_and_keeps_original_account() throws Exception {
        String username = "goalkeeper";
        mvc.perform(registrationRequest(username, PASSWORD)).andExpect(status().isCreated());
        String originalHash = passwordHash(username);

        mvc.perform(registrationRequest(username, "other-password"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("USERNAME_ALREADY_EXISTS"));

        assertThat(passwordHash(username)).isEqualTo(originalHash);
    }

    @Test
    void duplicate_insert_reports_username_conflict_after_another_registration_saves() {
        String username = "defender";
        UserModel first = UserModel.register(username, "first-hash");
        UserModel second = UserModel.register(username, "second-hash");
        users.save(first, UserRole.ROLE_USER);

        // Имитируем сохранение второго запроса, который уже прошёл проверку доступности логина.
        assertThatThrownBy(() -> users.save(second, UserRole.ROLE_USER)).isInstanceOf(UserNameAlreadyExist.class);
    }

    @Test
    void duplicate_email_keeps_its_original_database_error() {
        String email = "playmaker@example.test";
        UserModel first = new UserModel(null, "playmaker", null, Gender.MALE, "first-hash", email, null, null);
        UserModel second = new UserModel(null, "winger", null, Gender.FEMALE, "second-hash", email, null, null);
        users.save(first, UserRole.ROLE_USER);

        assertThatThrownBy(() -> users.save(second, UserRole.ROLE_USER)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void other_http_methods_still_require_authentication() throws Exception {
        var result = mvc.perform(get(REGISTER_URL).accept(MediaType.APPLICATION_JSON)).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"password\":\"test-password\"}",
        "{\"username\":\"invalid-registration\"}",
        "{\"username\":\"  \",\"password\":\"test-password\"}",
        "{\"username\":\"invalid-registration\",\"password\":\"  \"}"
    })
    void incomplete_registration_returns_bad_request(String body) throws Exception {
        var result = mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void malformed_registration_returns_error_code() throws Exception {
        String response = mvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();

        assertThat(response).contains("INVALID_REGISTRATION_REQUEST");
    }

    @Test
    void username_longer_than_the_storage_limit_returns_bad_request() throws Exception {
        String username = "a".repeat(256);
        var result = mvc.perform(registrationRequest(username, PASSWORD)).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    private String coachRequest(String username, Long teamId) {
        return
                """
                {
                  "username":"%s", "password":"test-password", "fullName":"Новый Тренер",
                  "email":"%s@example.test", "gender":"MALE", "requestedRole":"COACH",
                  "coach":{"teamId":%d,"qualificationLevel":"UEFA_C","coachesSince":"2020-02-01"}
                }
                """.formatted(username, username, teamId);
    }

    private MockHttpServletRequestBuilder registrationRequest(String username, String password) {
        String body = "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password);
        return post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @SuppressWarnings("PMD.SignatureDeclareThrowsException")
    private String login(String username) throws Exception {
        String body = "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, PASSWORD);
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader(AUTHORIZATION_HEADER);
    }

    private MockHttpServletRequestBuilder tournamentRequest(String bearer) {
        String body =
                """
                {"title":"Кубок", "playersPerTeam":7, "plannedTeamCount":16, "format":"CUP"}
                """;
        return post("/api/v1/tournaments").contentType(MediaType.APPLICATION_JSON)
                .header(AUTHORIZATION_HEADER, bearer).content(body);
    }

    private String passwordHash(String username) {
        return jdbc.sql("select password_hash from users where username = :username")
                .param("username", username)
                .query(String.class)
                .single();
    }
}
