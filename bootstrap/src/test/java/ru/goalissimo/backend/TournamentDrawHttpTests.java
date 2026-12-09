package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Types;
import java.util.Optional;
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
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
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
class TournamentDrawHttpTests {

    private static final String DRAW = "/api/v1/tournaments/{tournamentId}/draw";
    private static final String POTS = DRAW + "/{drawId}/pots";
    private static final String CONFIRMATION = DRAW + "/{drawId}/confirmation";
    private static final String TEAM_PATH = "/api/v1/tournaments/{tournamentId}/teams/{teamId}";
    private static final String DETAIL = "$.detail";
    private static final String PHASE = "$.phase";
    private static final String TOURNAMENT_PARAM = "tournament";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final ObjectMapper json;

    @Autowired
    TournamentDrawHttpTests(MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer, ObjectMapper json) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.json = json;
    }

    @Test
    void previews_pots_confirms_them_and_persists_the_reviewed_draw() throws Exception {
        // Arrange
        long owner = organizer("draw-http-organizer");
        long tournamentId = tournament(owner, "CUP_WITH_GROUP_STAGE", 2);
        long first = participant(tournamentId);
        long second = participant(tournamentId);
        long third = participant(tournamentId);
        long fourth = participant(tournamentId);
        final String auth = bearer(owner, UserRole.ROLE_ORGANIZER);
        var body = "{\"ratings\":{\"%d\":400,\"%d\":300,\"%d\":200,\"%d\":100}}"
                .formatted(first, second, third, fourth);

        // Act
        var prepared = mvc.perform(MockMvcRequestBuilders.post(DRAW, tournamentId)
                .header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        long drawId = json.readTree(prepared.andReturn().getResponse().getContentAsString()).path("id").asLong();
        final var preview = mvc.perform(MockMvcRequestBuilders.get(DRAW, tournamentId)
                .header(HttpHeaders.AUTHORIZATION, auth));
        final var confirmation = MockMvcRequestBuilders.put(CONFIRMATION, tournamentId, drawId)
                .header(HttpHeaders.AUTHORIZATION, auth);
        final var early = mvc.perform(confirmation);
        var draft = mvc.perform(MockMvcRequestBuilders.put(POTS, tournamentId, drawId)
                .header(HttpHeaders.AUTHORIZATION, auth));
        var confirmed = mvc.perform(confirmation);
        var retry = mvc.perform(confirmation);
        var deniedRemoval = mvc.perform(MockMvcRequestBuilders.delete(TEAM_PATH, tournamentId, first)
                .header(HttpHeaders.AUTHORIZATION, auth));

        // Assert
        prepared.andExpect(jsonPath(PHASE).value("POTS_READY")).andExpect(jsonPath("$.layout").doesNotExist());
        preview.andExpect(status().isOk()).andExpect(jsonPath("$.pots[0][0]").value(first));
        early.andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("DRAW_POTS_CONFIRMATION_REQUIRED"));
        draft.andExpect(status().isOk()).andExpect(jsonPath(PHASE).value("DRAFT"))
                .andExpect(jsonPath("$.layout.groups.length()").value(2));
        confirmed.andExpect(status().isOk()).andExpect(jsonPath(PHASE).value("CONFIRMED"));
        retry.andExpect(status().isOk()).andExpect(MockMvcResultMatchers.content()
                .json(confirmed.andReturn().getResponse().getContentAsString()));
        deniedRemoval.andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("DRAW_ALREADY_CONFIRMED"));
        assertThat(savedPhase(tournamentId)).hasValue("CONFIRMED");
    }

    @Test
    void previews_a_cup_with_a_bye_and_rejects_a_stale_draft() throws Exception {
        // Arrange
        long owner = organizer("draw-http-cup");
        long tournamentId = tournament(owner, "CUP", null);
        long removed = participant(tournamentId);
        participant(tournamentId);
        participant(tournamentId);
        String auth = bearer(owner, UserRole.ROLE_ORGANIZER);

        // Act
        var draft = mvc.perform(MockMvcRequestBuilders.post(DRAW, tournamentId)
                .header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        long drawId = json.readTree(draft.andReturn().getResponse().getContentAsString()).path("id").asLong();
        mvc.perform(MockMvcRequestBuilders.delete(TEAM_PATH, tournamentId, removed)
                .header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        var stale = mvc.perform(MockMvcRequestBuilders.put(CONFIRMATION, tournamentId, drawId)
                .header(HttpHeaders.AUTHORIZATION, auth));

        // Assert
        draft.andExpect(jsonPath("$.layout.cupSlots[0].length()").value(2))
                .andExpect(jsonPath("$.layout.cupSlots[1].length()").value(1));
        stale.andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("DRAW_STALE"));
        assertThat(savedPhase(tournamentId)).hasValue("DRAFT");
    }

    @Test
    void rejects_foreign_organizers_untrusted_requests_and_invalid_ratings() throws Exception {
        final long owner = organizer("draw-http-access");
        final long tournamentId = tournament(owner, "CUP_WITH_GROUP_STAGE", 1);
        long foreign = organizer("draw-http-foreign");
        participant(tournamentId);
        participant(tournamentId);

        var anonymous = mvc.perform(MockMvcRequestBuilders.get(DRAW, tournamentId));
        var forbidden = mvc.perform(MockMvcRequestBuilders.post(DRAW, tournamentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(foreign, UserRole.ROLE_ORGANIZER)));
        var wrongRole = mvc.perform(MockMvcRequestBuilders.get(DRAW, tournamentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(owner, UserRole.ROLE_COACH)));
        final var invalid = mvc.perform(MockMvcRequestBuilders.post(DRAW, tournamentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(owner, UserRole.ROLE_ORGANIZER))
                .contentType(MediaType.APPLICATION_JSON).content("{\"ratings\":{\"0\":10}}"));

        anonymous.andExpect(status().isUnauthorized());
        forbidden.andExpect(status().isForbidden());
        wrongRole.andExpect(status().isForbidden());
        invalid.andExpect(status().isBadRequest());
        assertThat(savedPhase(tournamentId)).isEmpty();
    }

    @Test
    void redraw_invalidates_the_previous_draft_and_preserves_the_confirmed_replacement() throws Exception {
        // Arrange
        long owner = organizer("draw-http-redraw");
        long tournamentId = tournament(owner, "CUP", null);
        participant(tournamentId);
        participant(tournamentId);
        String auth = bearer(owner, UserRole.ROLE_ORGANIZER);
        var draw = mvc.perform(MockMvcRequestBuilders.post(DRAW, tournamentId)
                .header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        long drawId = json.readTree(draw.andReturn().getResponse().getContentAsString()).path("id").asLong();
        String redraw = DRAW + "/{drawId}/redraw";

        // Act
        var replacement = mvc.perform(MockMvcRequestBuilders.post(redraw, tournamentId, drawId)
                .header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        long nextId = json.readTree(replacement.andReturn().getResponse().getContentAsString()).path("id").asLong();
        var stale = mvc.perform(MockMvcRequestBuilders.put(CONFIRMATION, tournamentId, drawId)
                .header(HttpHeaders.AUTHORIZATION, auth));
        var confirmed = mvc.perform(MockMvcRequestBuilders.put(CONFIRMATION, tournamentId, nextId)
                .header(HttpHeaders.AUTHORIZATION, auth));
        final var denied = mvc.perform(MockMvcRequestBuilders.post(redraw, tournamentId, nextId)
                .header(HttpHeaders.AUTHORIZATION, auth));

        // Assert
        assertThat(nextId).isNotEqualTo(drawId);
        stale.andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("DRAW_STALE"));
        confirmed.andExpect(status().isOk()).andExpect(jsonPath(PHASE).value("CONFIRMED"));
        denied.andExpect(status().isConflict()).andExpect(jsonPath(DETAIL).value("DRAW_ALREADY_CONFIRMED"));
    }

    private long organizer(String name) {
        long userId = jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", name).query(Long.class).single();
        jdbc.sql("INSERT INTO organizers (user_id) VALUES (:userId)").param("userId", userId).update();
        return userId;
    }

    private long tournament(long owner, String format, Integer groups) {
        return jdbc.sql(
                """
                INSERT INTO tournaments (organizer_id, title, tournament_type,
                                         players_per_team, planned_team_count, groups_per_tournament)
                SELECT organizer_id, 'Кубок', :format, 7, 8, :groups FROM organizers WHERE user_id = :owner
                RETURNING tournament_id
                """).param("owner", owner).param("format", format)
                .param("groups", groups, Types.INTEGER).query(Long.class).single();
    }

    private long participant(long tournamentId) {
        long teamId = jdbc.sql("INSERT INTO teams (title) VALUES ('Участник') RETURNING team_id")
                .query(Long.class).single();
        jdbc.sql("INSERT INTO teams_tournaments (team_id, tournament_id) VALUES (:team, :tournament)")
                .param("team", teamId).param(TOURNAMENT_PARAM, tournamentId).update();
        return teamId;
    }

    private String bearer(long userId, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(userId, "draw-http", Set.of(role)));
    }

    private Optional<String> savedPhase(long tournamentId) {
        return jdbc.sql("SELECT phase FROM tournament_draws WHERE tournament_id = :tournament")
                .param(TOURNAMENT_PARAM, tournamentId).query(String.class).optional();
    }
}
