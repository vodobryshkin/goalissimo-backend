package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

@Testcontainers
@SpringBootTest(properties = "spring.jpa.open-in-view=false")
@AutoConfigureMockMvc
class MatchResultsReadHttpTests {

    private static final String RESULTS_PATH = "/api/v1/matches/results";
    private static final String DETAIL_PATH = "/api/v1/matches/{matchId}";
    private static final String FIRST_ID = "$.items[0].id";
    private static final String TOTAL_COUNT = "$.totalElements";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final TournamentScheduleFixture fixtures;

    @Autowired
    MatchResultsReadHttpTests(
            MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer,
            TournamentDrawInPort draws, TournamentStadiumsInPort stadiums
    ) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
    }

    @Test
    void searches_only_finished_confirmed_matches_before_paginating_newest_first() throws Exception {
        long owner = fixtures.organizer("completed-catalog-owner");
        long north = fixtures.team("Политех Север");
        long south = fixtures.team("Юг");
        long west = fixtures.team("Запад");
        long teamTournament = fixtures.tournament(owner, List.of(north, south), "Первенство");
        long titleTournament = fixtures.tournament(owner, List.of(north, south, west), "Кубок Политеха");
        long otherTournament = fixtures.tournament(owner, List.of(south, west), "Осенняя лига");
        long firstArena = fixtures.attachStadium(owner, teamTournament, "Северная арена");
        long secondArena = fixtures.attachStadium(owner, titleTournament, "Кубковая арена");
        long otherArena = fixtures.attachStadium(owner, otherTournament, "Городская арена");
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).withNano(0);
        OffsetDateTime earlier = now.minusHours(3);

        long newest = fixtures.publishMatch(teamTournament, firstArena, north, south, now.minusHours(2));
        long older = fixtures.publishMatch(teamTournament, firstArena, south, north, earlier);
        long tie = fixtures.publishMatch(titleTournament, secondArena, west, south, earlier);
        long future = fixtures.publishMatch(titleTournament, secondArena, south, west, now.plusDays(1));
        long unrelated = fixtures.publishMatch(otherTournament, otherArena, west, south, now.minusHours(1));
        fixtures.publishMatch(titleTournament, secondArena, south, north, now.minusHours(1));
        for (long match : List.of(newest, older, tie, future, unrelated)) {
            confirmScore(match);
        }

        String auth = bearer(owner, UserRole.ROLE_USER);
        var firstPage = mvc.perform(searchPage(auth, "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath(FIRST_ID).value(newest))
                .andExpect(jsonPath("$.items[0].score.firstTeamScore").value(0))
                .andExpect(jsonPath("$.items[0].score.secondTeamScore").value(0))
                .andExpect(jsonPath(TOTAL_COUNT).value(3))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andReturn().getResponse();
        mvc.perform(searchPage(auth, "1")).andExpect(status().isOk())
                .andExpect(jsonPath(FIRST_ID).value(tie)).andExpect(jsonPath(TOTAL_COUNT).value(3));
        mvc.perform(searchPage(auth, "2")).andExpect(status().isOk())
                .andExpect(jsonPath(FIRST_ID).value(older)).andExpect(jsonPath(TOTAL_COUNT).value(3));

        assertThat(firstPage.getContentType()).isEqualTo("application/json");
    }

    @Test
    void requires_jwt_and_valid_pagination_for_results() throws Exception {
        int anonymous = mvc.perform(get(RESULTS_PATH)).andReturn().getResponse().getStatus();
        long user = fixtures.user("completed-catalog-viewer");
        var request = get(RESULTS_PATH).header(HttpHeaders.AUTHORIZATION, bearer(user, UserRole.ROLE_PLAYER));
        int invalid = mvc.perform(request.param("page", "2147483647").param("size", "20"))
                .andReturn().getResponse().getStatus();

        assertThat(List.of(anonymous, invalid)).containsExactly(401, 400);
    }

    @Test
    void shows_the_card_and_includes_score_only_for_a_finished_match_with_a_result() throws Exception {
        long owner = fixtures.organizer("completed-detail-owner");
        long home = fixtures.team("Восток");
        long away = fixtures.team("Юг");
        long tournament = fixtures.tournament(owner, List.of(home, away), "Детали матча");
        long stadium = fixtures.attachStadium(owner, tournament, "Поле");
        OffsetDateTime end = OffsetDateTime.now(ZoneOffset.UTC).withNano(0).minusHours(1);
        long finished = fixtures.publishMatch(tournament, stadium, home, away, end);
        long upcoming = fixtures.publishMatch(tournament, stadium, away, home, end.plusDays(2));
        String auth = bearer(owner, UserRole.ROLE_COACH);

        mvc.perform(detail(finished, auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.score").doesNotHaveJsonPath());
        confirmScore(finished);
        confirmScore(upcoming);
        mvc.perform(detail(upcoming, auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.score").doesNotHaveJsonPath());
        var result = mvc.perform(detail(finished, auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(finished))
                .andExpect(jsonPath("$.tournament.id").value(tournament))
                .andExpect(jsonPath("$.firstTeam.title").value("Восток"))
                .andExpect(jsonPath("$.secondTeam.title").value("Юг"))
                .andExpect(jsonPath("$.stadium.id").value(stadium))
                .andExpect(jsonPath("$.start").value(end.minusHours(1).toInstant().toString()))
                .andExpect(jsonPath("$.end").value(end.toInstant().toString()))
                .andExpect(jsonPath("$.score.firstTeamScore").value(0))
                .andExpect(jsonPath("$.score.secondTeamScore").value(0))
                .andReturn().getResponse();

        assertThat(result.getContentType()).isEqualTo("application/json");
    }

    @Test
    void requires_jwt_and_distinguishes_invalid_and_missing_match_ids() throws Exception {
        int anonymous = mvc.perform(get(DETAIL_PATH, Long.MAX_VALUE)).andReturn().getResponse().getStatus();
        long user = fixtures.user("completed-detail-viewer");
        String auth = bearer(user, UserRole.ROLE_REFEREE);
        int invalid = mvc.perform(detail(0, auth)).andReturn().getResponse().getStatus();
        int missing = mvc.perform(detail(Long.MAX_VALUE, auth)).andReturn().getResponse().getStatus();

        assertThat(List.of(anonymous, invalid, missing)).containsExactly(401, 400, 404);
    }

    private void confirmScore(long match) {
        jdbc.sql(
                """
                UPDATE matches SET first_team_score = 0, second_team_score = 0, result_confirmed_at = now()
                WHERE match_id = :match
                """).param("match", match).update();
    }

    private String bearer(long user, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(user, "result-viewer", Set.of(role)));
    }

    private static MockHttpServletRequestBuilder searchPage(String auth, String page) {
        return get(RESULTS_PATH).header(HttpHeaders.AUTHORIZATION, auth)
                .param("query", "  пОЛИТЕХ  ").param("page", page).param("size", "1");
    }

    private static MockHttpServletRequestBuilder detail(long match, String auth) {
        return get(DETAIL_PATH, match).header(HttpHeaders.AUTHORIZATION, auth);
    }
}
