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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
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
@SpringBootTest
@AutoConfigureMockMvc
class UpcomingMatchHttpTests {

    private static final String PATH = "/api/v1/matches/upcoming";
    private static final String SEARCH = "  пОЛИТЕХ  ";
    private static final String TOTAL_ELEMENTS = "$.totalElements";
    private static final String TOTAL_PAGES = "$.totalPages";
    private static final String FIRST_ITEM_ID = "$.items[0].id";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;
    private final TournamentScheduleFixture fixtures;

    @Autowired
    UpcomingMatchHttpTests(
            MockMvc mvc, JdbcClient jdbc, JwtAccessTokenIssuer issuer,
            TournamentDrawInPort draws, TournamentStadiumsInPort stadiums
    ) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.issuer = issuer;
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
    }

    @Test
    void requires_a_valid_bearer_token() throws Exception {
        int anonymous = mvc.perform(get(PATH)).andReturn().getResponse().getStatus();
        int invalid = mvc.perform(read("Bearer invalid")).andReturn().getResponse().getStatus();

        assertThat(List.of(anonymous, invalid)).containsOnly(401);
    }

    @ParameterizedTest
    @EnumSource(UserRole.class)
    void accepts_every_role_with_default_pagination(UserRole role) throws Exception {
        String auth = bearer(fixtures.user("upcoming-" + role.name()), role);

        var result = mvc.perform(read(auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void searches_tournament_and_team_before_paginating_and_excludes_started_matches() throws Exception {
        long owner = fixtures.organizer("upcoming-owner");
        long north = fixtures.team("Север");
        long south = fixtures.team("Юг");
        long polytech = fixtures.team("Политех Юниоры");
        long otherTournament = fixtures.tournament(owner, List.of(north, south), "Первенство");
        long teamTournament = fixtures.tournament(owner, List.of(north, polytech), "Кубок");
        long matchingTournament = fixtures.tournament(owner, List.of(north, south), "Лига Политеха");
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).withNano(0);
        OffsetDateTime start = now.plusDays(2);

        publish(owner, otherTournament, north, south, start.minusDays(1));
        long teamMatch = publish(owner, teamTournament, north, polytech, start);
        long tournamentMatch = publish(owner, matchingTournament, south, north, start);
        publish(owner, teamTournament, polytech, north, now.minusMinutes(30));
        String auth = bearer(owner, UserRole.ROLE_ORGANIZER);

        var firstPage = mvc.perform(searchPage(auth, "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(FIRST_ITEM_ID).value(teamMatch))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].tournament.id").value(teamTournament))
                .andExpect(jsonPath("$.items[0].firstTeam.title").value("Север"))
                .andExpect(jsonPath("$.items[0].secondTeam.title").value("Политех Юниоры"))
                .andExpect(jsonPath("$.items[0].stadium.title").value("Арена"))
                .andExpect(jsonPath("$.items[0].start").value(start.toInstant().toString()))
                .andExpect(jsonPath("$.items[0].end").value(start.plusHours(1).toInstant().toString()))
                .andExpect(jsonPath(TOTAL_ELEMENTS).value(2))
                .andExpect(jsonPath(TOTAL_PAGES).value(2))
                .andReturn().getResponse();
        mvc.perform(searchPage(auth, "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(FIRST_ITEM_ID).value(tournamentMatch))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath(TOTAL_ELEMENTS).value(2));
        mvc.perform(searchPage(auth, "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath(TOTAL_ELEMENTS).value(2));

        assertThat(firstPage.getContentType()).isEqualTo("application/json");
    }

    @ParameterizedTest
    @CsvSource({"-1,20", "0,0", "0,101", "not-a-number,20", "2147483647,100"})
    void rejects_invalid_pagination(String page, String size) throws Exception {
        String auth = bearer(fixtures.user("upcoming-page-" + page + "-" + size), UserRole.ROLE_USER);

        var response = mvc.perform(read(auth).param("page", page).param("size", size))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(400);
    }

    private long publish(
            long owner, long tournament, long firstTeam, long secondTeam, OffsetDateTime start
    ) {
        long stadium = fixtures.attachStadium(owner, tournament, "Арена");
        return jdbc.sql(
                """
                INSERT INTO matches (tournament_id, first_team_id, second_team_id, stadium_id, start_time, end_time)
                VALUES (:tournament, :first, :second, :stadium, :start, :end)
                RETURNING match_id
                """).param("tournament", tournament).param("first", firstTeam)
                .param("second", secondTeam).param("stadium", stadium)
                .param("start", start).param("end", start.plusHours(1)).query(Long.class).single();
    }

    private String bearer(long user, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(user, "upcoming-viewer", Set.of(role)));
    }

    private static MockHttpServletRequestBuilder read(String auth) {
        return get(PATH).header(HttpHeaders.AUTHORIZATION, auth);
    }

    private static MockHttpServletRequestBuilder searchPage(String auth, String page) {
        return read(auth).param("query", SEARCH).param("page", page).param("size", "1");
    }
}
