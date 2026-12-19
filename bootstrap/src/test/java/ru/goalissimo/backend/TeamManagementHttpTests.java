package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.hamcrest.Matchers;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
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
    private static final String ROSTER = TEAMS + "/{teamId}/roster";
    private static final String ROSTER_PLAYER = ROSTER + "/{playerId}";
    private static final String SNAPSHOT = "/api/v1/tournaments/{tournamentId}/teams/{teamId}/roster";
    private static final String TEAM_PARAM = "team";
    private static final String COACH_PARAM = "coach";
    private static final String TOURNAMENT_PARAM = "tournament";
    private static final String PLAYER_PARAM = "player";
    private static final String ERROR_DETAIL = "$.detail";
    private static final String UNAVAILABLE_TEAM_BODY = "{\"title\":\"Недоступная команда\"}";
    private static final String FIRST_PLAYER = "$.players[0].id";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final TransactionTemplate transactions;

    @Autowired
    TeamManagementHttpTests(
            MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer, PlatformTransactionManager transactionManager
    ) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Test
    void searches_by_title_before_paginating_the_team_catalog() throws Exception {
        // Arrange
        String title = "Каталог Бета";
        String logo = "https://example.org/catalog-beta.png";
        final long matchingTeam = jdbc.sql("INSERT INTO teams (title, logo_link) VALUES (:title, :logo) RETURNING team_id")
                .param("title", title).param("logo", logo).query(Long.class).single();
        team("Каталог Альфа");
        team("00 Вне выборки");
        String auth = bearer(user("catalog-reader"), UserRole.ROLE_USER);

        // Act
        var result = mvc.perform(MockMvcRequestBuilders.get(TEAMS).header(HttpHeaders.AUTHORIZATION, auth)
                .param("query", "  кАТАЛОГ  ").param("page", "1").param("size", "1"));

        // Assert
        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(200);
        result.andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(matchingTeam))
                .andExpect(jsonPath("$.items[0].title").value(title))
                .andExpect(jsonPath("$.items[0].logoLink").value(logo))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void returns_an_empty_catalog_page_when_no_team_matches() throws Exception {
        String auth = bearer(user("catalog-coach"), UserRole.ROLE_COACH);

        var result = mvc.perform(MockMvcRequestBuilders.get(TEAMS)
                .header(HttpHeaders.AUTHORIZATION, auth).param("query", "Каталог без совпадений"));

        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(200);
        result.andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void lists_teams_without_a_search_query() throws Exception {
        team("Команда без логотипа");
        String auth = bearer(user("catalog-viewer"), UserRole.ROLE_USER);

        var result = mvc.perform(MockMvcRequestBuilders.get(TEAMS).header(HttpHeaders.AUTHORIZATION, auth));

        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(200);
        result.andExpect(jsonPath("$.items").isNotEmpty())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void requires_authentication_and_valid_catalog_pagination() throws Exception {
        String auth = bearer(user("catalog-pagination"), UserRole.ROLE_USER);

        var guest = mvc.perform(MockMvcRequestBuilders.get(TEAMS));
        var invalidSize = mvc.perform(MockMvcRequestBuilders.get(TEAMS)
                .header(HttpHeaders.AUTHORIZATION, auth).param("size", "101"));
        var invalidOffset = mvc.perform(MockMvcRequestBuilders.get(TEAMS)
                .header(HttpHeaders.AUTHORIZATION, auth).param("page", "2147483647"));

        guest.andExpect(status().isUnauthorized());
        invalidSize.andExpect(status().isBadRequest()).andExpect(jsonPath(ERROR_DETAIL).value("INVALID_TEAM_REQUEST"));
        assertThat(invalidOffset.andReturn().getResponse().getStatus()).isEqualTo(400);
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
                .param(COACH_PARAM, coachId).param(TEAM_PARAM, teamId).update();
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
                .param(COACH_PARAM, coachId).query(Long.class).list()).containsExactly(teamId);
        assertThat(jdbc.sql("SELECT team_id FROM coach_team_requests WHERE coach_id = :coach")
                .param(COACH_PARAM, coachId).query(Long.class).optional()).isEmpty();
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

    @Test
    void roster_reads_candidates_and_keeps_the_player_in_other_teams_after_removal() throws Exception {
        long coachUserId = user("roster-own-coach");
        long coachId = coach(coachUserId);
        long teamId = team("Команда тренера");
        long otherTeamId = team("Вторая команда тренера");
        confirm(coachId, teamId);
        confirm(coachId, otherTeamId);
        long playerId = player("roster-player");
        String auth = bearer(coachUserId, UserRole.ROLE_COACH);

        final var initial = mvc.perform(MockMvcRequestBuilders.get(ROSTER, teamId)
                .header(HttpHeaders.AUTHORIZATION, auth));
        mvc.perform(MockMvcRequestBuilders.put(ROSTER_PLAYER, otherTeamId, playerId)
                .header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        var request = MockMvcRequestBuilders.put(ROSTER_PLAYER, teamId, playerId)
                .header(HttpHeaders.AUTHORIZATION, auth);
        final var first = mvc.perform(request);
        final var retry = mvc.perform(request);
        var delete = MockMvcRequestBuilders.delete(ROSTER_PLAYER, teamId, playerId)
                .header(HttpHeaders.AUTHORIZATION, auth);
        final var removed = mvc.perform(delete);
        final var removalRetry = mvc.perform(delete);

        initial.andExpect(status().isOk()).andExpect(jsonPath("$.team.title").value("Команда тренера"))
                .andExpect(jsonPath("$.availablePlayers[*].displayName").value(Matchers.hasItem("roster-player")));
        first.andExpect(status().isOk()).andExpect(jsonPath(FIRST_PLAYER).value(playerId));
        retry.andExpect(status().isOk()).andExpect(jsonPath("$.players.length()").value(1));
        removed.andExpect(status().isOk()).andExpect(jsonPath("$.players").isEmpty());
        removalRetry.andExpect(status().isOk()).andExpect(jsonPath("$.players").isEmpty());
        assertThat(jdbc.sql("SELECT team_id FROM teams_players WHERE player_id = :player")
                .param(PLAYER_PARAM, playerId).query(Long.class).list()).containsExactly(otherTeamId);
    }

    @Test
    void roster_rejects_pending_and_foreign_coaches_and_unknown_players() throws Exception {
        long teamId = team("Состав с проверкой доступа");
        long owner = user("roster-owner");
        confirm(coach(owner), teamId);
        long pending = user("roster-pending");
        jdbc.sql("INSERT INTO coach_team_requests (coach_id, team_id) VALUES (:coach, :team)")
                .param(COACH_PARAM, coach(pending)).param(TEAM_PARAM, teamId).update();
        long foreign = user("roster-foreign");
        confirm(coach(foreign), team("Чужая команда"));

        var pendingRead = mvc.perform(MockMvcRequestBuilders.get(ROSTER, teamId)
                .header(HttpHeaders.AUTHORIZATION, bearer(pending, UserRole.ROLE_COACH)));
        var foreignDelete = mvc.perform(MockMvcRequestBuilders.delete(ROSTER_PLAYER, teamId, 1)
                .header(HttpHeaders.AUTHORIZATION, bearer(foreign, UserRole.ROLE_COACH)));
        var unknownPlayer = mvc.perform(MockMvcRequestBuilders.put(ROSTER_PLAYER, teamId, Long.MAX_VALUE)
                .header(HttpHeaders.AUTHORIZATION, bearer(owner, UserRole.ROLE_COACH)));

        pendingRead.andExpect(status().isForbidden()).andExpect(jsonPath(ERROR_DETAIL).value("TEAM_COACH_REQUIRED"));
        foreignDelete.andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_DETAIL).value("TEAM_COACH_REQUIRED"));
        unknownPlayer.andExpect(status().isNotFound()).andExpect(jsonPath(ERROR_DETAIL).value("PLAYER_NOT_FOUND"));
        assertThat(jdbc.sql("SELECT count(*) FROM teams_players WHERE team_id = :team")
                .param(TEAM_PARAM, teamId).query(Long.class).single()).isZero();
    }

    @Test
    void snapshot_preserves_the_confirmed_players_after_editing_the_team() throws Exception {
        // Arrange
        final long tournamentId = tournament("snapshot-organizer");
        long teamId = team("Заявляемый состав");
        long coachUserId = user("snapshot-coach");
        confirm(coach(coachUserId), teamId);
        enter(tournamentId, teamId);
        long first = player("snapshot-first");
        final long second = player("snapshot-second");
        addToRoster(teamId, first);
        addToRoster(teamId, second);
        String auth = bearer(coachUserId, UserRole.ROLE_COACH);

        // Act
        var request = MockMvcRequestBuilders.put(SNAPSHOT, tournamentId, teamId)
                .header(HttpHeaders.AUTHORIZATION, auth);
        var initial = mvc.perform(request);
        mvc.perform(MockMvcRequestBuilders.delete(ROSTER_PLAYER, teamId, first)
                .header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        var retry = mvc.perform(request);

        // Assert
        initial.andExpect(status().isOk()).andExpect(jsonPath("$.tournamentId").value(tournamentId))
                .andExpect(jsonPath("$.teamId").value(teamId)).andExpect(jsonPath("$.playerIds[0]").value(first));
        retry.andExpect(status().isOk()).andExpect(jsonPath("$.playerIds.length()").value(2))
                .andExpect(jsonPath("$.playerIds[0]").value(first)).andExpect(jsonPath("$.playerIds[1]").value(second));
        assertThat(jdbc.sql(
                """
                SELECT player_id FROM tournament_team_roster_players WHERE tournament_id = :tournament AND team_id = :team
                ORDER BY player_id
                """).param(TOURNAMENT_PARAM, tournamentId).param(TEAM_PARAM, teamId).query(Long.class).list())
                .containsExactly(first, second);
    }

    @Test
    void snapshot_requires_tournament_entry_enough_players_and_a_confirmed_coach() throws Exception {
        long tournamentId = tournament("snapshot-errors-organizer");
        long teamId = team("Неполный состав");
        long coachUserId = user("snapshot-errors-coach");
        confirm(coach(coachUserId), teamId);
        var request = MockMvcRequestBuilders.put(SNAPSHOT, tournamentId, teamId)
                .header(HttpHeaders.AUTHORIZATION, bearer(coachUserId, UserRole.ROLE_COACH));
        var foreign = MockMvcRequestBuilders.put(SNAPSHOT, tournamentId, teamId)
                .header(HttpHeaders.AUTHORIZATION, bearer(user("snapshot-foreign"), UserRole.ROLE_COACH));

        var notEntered = mvc.perform(request);
        enter(tournamentId, teamId);
        var tooSmall = mvc.perform(request);
        var forbidden = mvc.perform(foreign);

        notEntered.andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_DETAIL).value("TOURNAMENT_TEAM_NOT_PARTICIPATING"));
        tooSmall.andExpect(status().isConflict()).andExpect(jsonPath(ERROR_DETAIL).value("TEAM_ROSTER_TOO_SMALL"));
        forbidden.andExpect(status().isForbidden()).andExpect(jsonPath(ERROR_DETAIL).value("TEAM_COACH_REQUIRED"));
        assertThat(jdbc.sql("SELECT count(*) FROM tournament_team_roster_players WHERE team_id = :team")
                .param(TEAM_PARAM, teamId).query(Long.class).single()).isZero();
    }

    @Test
    void snapshot_waits_for_a_concurrent_roster_edit_and_copies_the_committed_state() throws Exception {
        // Arrange
        long tournamentId = tournament("snapshot-concurrent-organizer");
        long teamId = team("Одновременное изменение");
        long coachUserId = user("snapshot-concurrent-coach");
        confirm(coach(coachUserId), teamId);
        enter(tournamentId, teamId);
        long removed = player("snapshot-concurrent-removed");
        long kept = player("snapshot-concurrent-kept");
        long added = player("snapshot-concurrent-added");
        addToRoster(teamId, removed);
        addToRoster(teamId, kept);
        var confirmation = MockMvcRequestBuilders.put(SNAPSHOT, tournamentId, teamId)
                .header(HttpHeaders.AUTHORIZATION, bearer(coachUserId, UserRole.ROLE_COACH));
        var editing = new CountDownLatch(1);

        // Act
        try (var executor = Executors.newSingleThreadExecutor()) {
            var edit = executor.submit(() -> transactions.executeWithoutResult(status -> {
                jdbc.sql("SELECT team_id FROM teams WHERE team_id = :team FOR NO KEY UPDATE")
                        .param(TEAM_PARAM, teamId).query(Long.class).single();
                jdbc.sql("DELETE FROM teams_players WHERE team_id = :team AND player_id = :player")
                        .param(TEAM_PARAM, teamId).param(PLAYER_PARAM, removed).update();
                editing.countDown();
                Awaitility.await().atMost(Duration.ofSeconds(8)).until(this::hasRosterLockWaiter);
                addToRoster(teamId, added);
            }));
            assertThat(editing.await(5, TimeUnit.SECONDS)).isTrue();
            var result = mvc.perform(confirmation).andExpect(status().isOk());
            edit.get(10, TimeUnit.SECONDS);

            // Assert
            result.andExpect(jsonPath("$.playerIds.length()").value(2))
                    .andExpect(jsonPath("$.playerIds[0]").value(kept)).andExpect(jsonPath("$.playerIds[1]").value(added));
        }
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

    private long player(String username) {
        return jdbc.sql("INSERT INTO players (user_id) VALUES (:id) RETURNING player_id")
                .param("id", user(username)).query(Long.class).single();
    }

    private void confirm(long coachId, long teamId) {
        jdbc.sql("INSERT INTO teams_coaches (coach_id, team_id) VALUES (:coach, :team)")
                .param(COACH_PARAM, coachId).param(TEAM_PARAM, teamId).update();
    }

    private long tournament(String username) {
        return jdbc.sql(
                """
                INSERT INTO tournaments (organizer_id, title, tournament_type, players_per_team, planned_team_count)
                SELECT organizer_id, 'Кубок', 'CUP', 2, 4 FROM organizers WHERE user_id = :id
                RETURNING tournament_id
                """).param("id", organizer(username)).query(Long.class).single();
    }

    private void enter(long tournamentId, long teamId) {
        jdbc.sql("INSERT INTO teams_tournaments (tournament_id, team_id) VALUES (:tournament, :team)")
                .param(TOURNAMENT_PARAM, tournamentId).param(TEAM_PARAM, teamId).update();
    }

    private void addToRoster(long teamId, long playerId) {
        jdbc.sql("INSERT INTO teams_players (team_id, player_id) VALUES (:team, :player)")
                .param(TEAM_PARAM, teamId).param(PLAYER_PARAM, playerId).update();
    }

    private boolean hasRosterLockWaiter() {
        return jdbc.sql(
                """
                SELECT EXISTS (
                    SELECT 1 FROM pg_stat_activity WHERE wait_event_type = 'Lock'
                    AND query LIKE '%FROM teams%FOR NO KEY UPDATE%'
                )
                """).query(Boolean.class).single();
    }

    private String bearer(long id, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(id, "team-test", Set.of(role)));
    }
}
