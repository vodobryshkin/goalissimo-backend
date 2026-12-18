package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.port.in.AssignMatchRefereeInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;

@Testcontainers
@SpringBootTest
class MatchRefereePostgresTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Test
    void replacesOnlyTheSelectedMatchAssignment(
            @Autowired AssignMatchRefereeInPort assignments, @Autowired JdbcClient jdbc,
            @Autowired TournamentDrawInPort draws, @Autowired TournamentStadiumsInPort stadiums
    ) {
        var fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
        long owner = fixtures.organizer("assignment-owner");
        var editor = new MatchEditor(owner, true, false);
        long home = fixtures.team("Home");
        long away = fixtures.team("Away");
        long tournament = fixtures.tournament(owner, List.of(home, away));
        long stadium = fixtures.attachStadium(owner, tournament, "Arena");
        var end = OffsetDateTime.now();
        long first = fixtures.publishMatch(tournament, stadium, home, away, end);
        long second = fixtures.publishMatch(tournament, stadium, away, home, end.plusDays(1));
        int original = referee(fixtures, "original");
        int replacement = referee(fixtures, "replacement");

        assignments.assign(first, editor, original);
        assignments.assign(second, editor, original);
        assignments.assign(first, editor, replacement);
        assignments.assign(first, editor, replacement);

        assertThat(jdbc.sql("SELECT referee_id FROM matches WHERE tournament_id = :id ORDER BY match_id")
                .param("id", tournament).query(Integer.class).list()).containsExactly(replacement, original);
    }

    private static int referee(TournamentScheduleFixture fixtures, String name) {
        long user = fixtures.user(name);
        fixtures.grantRefereeRole(user);
        return fixtures.refereeProfile(user);
    }
}
