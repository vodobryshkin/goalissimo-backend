package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PlayerCatalogHttpTests {

    private static final String PLAYERS = "/api/v1/players";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;

    @Autowired
    PlayerCatalogHttpTests(MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
    }

    @Test
    void searches_by_player_or_team_before_paginating_without_duplicate_players() throws Exception {
        player(user("catalog-first", "Альфа Каталог"), UserRole.ROLE_PLAYER);
        long second = player(user("catalog-second", "Бета Игрок"), UserRole.ROLE_PLAYER);
        player(user("catalog-outside", "А Игрок вне поиска"), UserRole.ROLE_PLAYER);
        addToTeam(second, "Каталог Синие");
        addToTeam(second, "Каталог Красные");
        String auth = bearer("catalog-search-reader");

        var result = mvc.perform(get(PLAYERS).header(HttpHeaders.AUTHORIZATION, auth)
                .param("query", "  кАТАЛОГ  ").param("page", "1").param("size", "1"));

        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(200);
        result.andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].playerId").value(second))
                .andExpect(jsonPath("$.items[0].displayName").value("Бета Игрок"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));

        mvc.perform(get(PLAYERS).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].displayName", hasItem("Альфа Каталог")))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void includes_only_accounts_with_both_a_player_role_and_a_profile() throws Exception {
        final long actualPlayer = player(user("catalog-role-player", "  "), UserRole.ROLE_PLAYER);
        player(user("catalog-role-coach", " "), UserRole.ROLE_COACH);
        grantRole(user("catalog-role-missing-profile", " "), UserRole.ROLE_PLAYER);

        var result = mvc.perform(get(PLAYERS).header(HttpHeaders.AUTHORIZATION, bearer("catalog-filter-reader"))
                .param("query", "catalog-role"));

        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(200);
        result.andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].playerId").value(actualPlayer))
                .andExpect(jsonPath("$.items[0].displayName").value("catalog-role-player"))
                .andExpect(jsonPath("$.items[0].avatarLink").value(nullValue()));
    }

    @Test
    void requires_authentication_and_valid_pagination() throws Exception {
        String auth = bearer("catalog-validation-reader");
        assertThat(mvc.perform(get(PLAYERS)).andReturn().getResponse().getStatus()).isEqualTo(401);
        mvc.perform(get(PLAYERS).header(HttpHeaders.AUTHORIZATION, auth).param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(PLAYERS).header(HttpHeaders.AUTHORIZATION, auth).param("size", "101"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(PLAYERS).header(HttpHeaders.AUTHORIZATION, auth).param("query", "без совпадений"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private String bearer(String username) {
        long viewer = user(username, "Читатель");
        grantRole(viewer, UserRole.ROLE_USER);
        return "Bearer " + issuer.issue(new UserLoginResult(viewer, username, Set.of(UserRole.ROLE_USER)));
    }

    private long user(String username, String fullName) {
        return jdbc.sql(
                        """
                        INSERT INTO users (username, full_name, password_hash)
                        VALUES (:username, :fullName, 'hash')
                        RETURNING user_id
                        """).param("username", username).param("fullName", fullName)
                .query(Long.class).single();
    }

    private long player(long userId, UserRole role) {
        grantRole(userId, role);
        return jdbc.sql("INSERT INTO players (user_id) VALUES (:user) RETURNING player_id")
                .param("user", userId).query(Long.class).single();
    }

    private void grantRole(long userId, UserRole role) {
        jdbc.sql("INSERT INTO authorities (user_id, authority_title) VALUES (:user, :role)")
                .param("user", userId).param("role", role.name()).update();
    }

    private void addToTeam(long playerId, String title) {
        long team = jdbc.sql("INSERT INTO teams (title) VALUES (:title) RETURNING team_id")
                .param("title", title).query(Long.class).single();
        jdbc.sql("INSERT INTO teams_players (team_id, player_id) VALUES (:team, :player)")
                .param("team", team).param("player", playerId).update();
    }
}
