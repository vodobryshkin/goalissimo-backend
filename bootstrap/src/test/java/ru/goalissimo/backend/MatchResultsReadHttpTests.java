package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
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
    private static final String PENDING_PATH = "/api/v1/matches/pending-results";
    private static final String UPCOMING_PATH = "/api/v1/matches/upcoming";
    private static final String DETAIL_PATH = "/api/v1/matches/{matchId}";
    private static final String FIRST_ID = "$.items[0].id";
    private static final String TOTAL_COUNT = "$.totalElements";
    private static final String SIZE_PARAM = "size";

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
    void searches_literal_substrings_in_both_match_catalogs() throws Exception {
        // Arrange
        long owner = fixtures.organizer("literal-search-owner");
        long home = fixtures.team("ФК Динамо_2 Юниоры");
        long away = fixtures.team("ФК Резерв 100% Юниоры");
        long otherHome = fixtures.team("ФК Динамо-2 Юниоры");
        long otherAway = fixtures.team("ФК Резерв 100 игроков");
        long tournament = fixtures.tournament(owner, List.of(home, away), "Кубок Юг\\Север");
        long otherTournament = fixtures.tournament(owner, List.of(otherHome, otherAway), "Кубок ЮгСевер");
        long stadium = fixtures.attachStadium(owner, tournament, "Арена");
        long otherStadium = fixtures.attachStadium(owner, otherTournament, "Другая арена");
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).withNano(0);

        final long upcoming = fixtures.publishMatch(tournament, stadium, home, away, now.plusDays(2));
        fixtures.publishMatch(otherTournament, otherStadium, otherHome, otherAway, now.plusDays(1));
        long finished = fixtures.publishMatch(tournament, stadium, away, home, now.minusHours(3));
        long otherFinished = fixtures.publishMatch(
                otherTournament, otherStadium, otherAway, otherHome, now.minusHours(2));
        confirmScore(finished);
        confirmScore(otherFinished);
        String auth = bearer(owner, UserRole.ROLE_USER);

        // Act
        var upcomingByHome = mvc.perform(searchFirstPage(UPCOMING_PATH, auth, "дИНАМО_2"));
        var upcomingByAway = mvc.perform(searchFirstPage(UPCOMING_PATH, auth, "рЕЗЕРВ 100%"));
        var upcomingByTournament = mvc.perform(searchFirstPage(UPCOMING_PATH, auth, "юГ\\сеВ"));
        var resultsByAway = mvc.perform(searchFirstPage(RESULTS_PATH, auth, "дИНАМО_2"));
        var resultsByHome = mvc.perform(searchFirstPage(RESULTS_PATH, auth, "рЕЗЕРВ 100%"));
        var resultsByTournament = mvc.perform(searchFirstPage(RESULTS_PATH, auth, "юГ\\сеВ"));

        // Assert
        assertAll(
                expectOnlyMatch(upcomingByHome, upcoming),
                expectOnlyMatch(upcomingByAway, upcoming),
                expectOnlyMatch(upcomingByTournament, upcoming),
                expectOnlyMatch(resultsByAway, finished),
                expectOnlyMatch(resultsByHome, finished),
                expectOnlyMatch(resultsByTournament, finished)
        );
    }

    @Test
    void requires_jwt_and_valid_pagination_for_results() throws Exception {
        int anonymous = mvc.perform(get(RESULTS_PATH)).andReturn().getResponse().getStatus();
        long user = fixtures.user("completed-catalog-viewer");
        var request = get(RESULTS_PATH).header(HttpHeaders.AUTHORIZATION, bearer(user, UserRole.ROLE_PLAYER));
        int invalid = mvc.perform(request.param("page", "2147483647").param(SIZE_PARAM, "20"))
                .andReturn().getResponse().getStatus();

        assertThat(List.of(anonymous, invalid)).containsExactly(401, 400);
    }

    @Test
    void restricts_pending_results_by_role_and_validates_pagination() throws Exception {
        long user = fixtures.user("pending-catalog-viewer");
        String player = bearer(user, UserRole.ROLE_PLAYER);
        String referee = bearer(user, UserRole.ROLE_REFEREE);

        assertAll(
                () -> mvc.perform(get(PENDING_PATH)).andExpect(status().isUnauthorized()),
                () -> mvc.perform(pendingResults(player)).andExpect(status().isForbidden()),
                () -> mvc.perform(pendingResults(referee).param(SIZE_PARAM, "101"))
                        .andExpect(status().isBadRequest()),
                () -> mvc.perform(pendingResults(referee)).andExpectAll(
                        status().isOk(), jsonPath("$.items").isEmpty(), jsonPath(TOTAL_COUNT).value(0))
        );
    }

    @Test
    void filters_pending_results_by_search_and_editor_before_paging() throws Exception {
        long owner = fixtures.organizer("pending-catalog-owner");
        long otherOrganizer = fixtures.organizer("pending-catalog-other");
        int refereeId = fixtures.eligibleReferee(owner);
        long north = fixtures.team("Север");
        long south = fixtures.team("Юг");
        long west = fixtures.team("Запад");
        List<Long> teams = List.of(north, south, west);
        long league = fixtures.tournament(owner, teams, "Лига");
        long cup = fixtures.tournament(owner, teams, "Кубок Севера");
        long other = fixtures.tournament(otherOrganizer, teams, "Чужой Кубок Севера");
        long leagueArena = fixtures.attachStadium(owner, league, "Поле Лиги");
        long cupArena = fixtures.attachStadium(owner, cup, "Кубковое поле");
        long otherArena = fixtures.attachStadium(otherOrganizer, other, "Другое поле");
        var now = OffsetDateTime.now(ZoneOffset.UTC).withNano(0);
        final long byTeam = fixtures.publishMatch(league, leagueArena, south, north, now.minusHours(1));
        long byTournament = fixtures.publishMatch(cup, cupArena, south, west, now.minusHours(1));
        long assigned = fixtures.publishMatch(other, otherArena, north, south, now.minusMinutes(15));
        assignReferee(assigned, refereeId);
        assignReferee(byTournament, refereeId);
        fixtures.publishMatch(other, otherArena, west, north, now.minusMinutes(5));
        fixtures.publishMatch(league, leagueArena, west, south, now.minusMinutes(5));
        fixtures.publishMatch(league, leagueArena, north, south, now.plusDays(1));
        confirmScore(fixtures.publishMatch(cup, cupArena, west, south, now.minusMinutes(10)));

        String organizer = bearer(owner, UserRole.ROLE_ORGANIZER);
        String referee = bearer(owner, UserRole.ROLE_REFEREE);
        String both = bearer(owner, UserRole.ROLE_ORGANIZER, UserRole.ROLE_REFEREE);

        assertAll(
                expectPendingPage(organizer, 0, byTournament, 2),
                expectPendingPage(organizer, 1, byTeam, 2),
                expectPendingPage(referee, 0, assigned, 2),
                expectPendingPage(referee, 1, byTournament, 2),
                expectPendingPage(both, 0, assigned, 3),
                expectPendingPage(both, 2, byTeam, 3)
        );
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

    private void assignReferee(long match, int referee) {
        jdbc.sql("UPDATE matches SET referee_id = :referee WHERE match_id = :match")
                .param("referee", referee).param("match", match).update();
    }

    private String bearer(long user, UserRole... roles) {
        return "Bearer " + issuer.issue(new UserLoginResult(user, "result-viewer", Set.of(roles)));
    }

    private Executable expectPendingPage(String auth, int page, long match, int total) {
        return () -> mvc.perform(pendingResults(auth).param("query", "  сЕВЕР  ")
                        .param(SIZE_PARAM, "1").param("page", Integer.toString(page)))
                .andExpectAll(
                        status().isOk(), jsonPath("$.items.length()").value(1),
                        jsonPath(FIRST_ID).value(match), jsonPath(TOTAL_COUNT).value(total),
                        jsonPath("$.items[0].score").doesNotHaveJsonPath()
                );
    }

    private static MockHttpServletRequestBuilder pendingResults(String auth) {
        return get(PENDING_PATH).header(HttpHeaders.AUTHORIZATION, auth);
    }

    private static MockHttpServletRequestBuilder searchPage(String auth, String page) {
        return get(RESULTS_PATH).header(HttpHeaders.AUTHORIZATION, auth)
                .param("query", "  пОЛИТЕХ  ").param("page", page).param(SIZE_PARAM, "1");
    }

    private static MockHttpServletRequestBuilder searchFirstPage(String path, String auth, String query) {
        // При полной странице Spring Data выполняет запрос подсчёта.
        return get(path).header(HttpHeaders.AUTHORIZATION, auth)
                .param("query", query).param(SIZE_PARAM, "1");
    }

    private static Executable expectOnlyMatch(ResultActions response, long match) {
        return () -> response.andExpectAll(
                status().isOk(),
                jsonPath("$.items.length()").value(1),
                jsonPath(FIRST_ID).value(match),
                jsonPath(TOTAL_COUNT).value(1)
        );
    }

    private static MockHttpServletRequestBuilder detail(long match, String auth) {
        return get(DETAIL_PATH, match).header(HttpHeaders.AUTHORIZATION, auth);
    }
}
