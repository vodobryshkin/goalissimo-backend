package ru.goalissimo.backend;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentStadiumCommand;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

final class TournamentScheduleFixture {

    private final JdbcClient jdbc;
    private final TournamentDrawInPort draws;
    private final TournamentStadiumsInPort stadiums;

    TournamentScheduleFixture(JdbcClient jdbc, TournamentDrawInPort draws, TournamentStadiumsInPort stadiums) {
        this.jdbc = jdbc;
        this.draws = draws;
        this.stadiums = stadiums;
    }

    long organizer(String username) {
        long id = user(username);
        jdbc.sql("INSERT INTO organizers (user_id) VALUES (:id)").param("id", id).update();
        return id;
    }

    long user(String username) {
        return jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", username).query(Long.class).single();
    }

    int refereeProfile(long userId) {
        return jdbc.sql(
                """
                INSERT INTO referees (user_id, referee_qualification_level) VALUES (:user, 'A')
                RETURNING referee_id
                """).param("user", userId).query(Integer.class).single();
    }

    int eligibleReferee(long userId) {
        jdbc.sql("INSERT INTO authorities (user_id, authority_title) VALUES (:user, 'ROLE_REFEREE')")
                .param("user", userId).update();
        return refereeProfile(userId);
    }

    long team(String title) {
        return jdbc.sql("INSERT INTO teams (title) VALUES (:title) RETURNING team_id")
                .param("title", title).query(Long.class).single();
    }

    long tournament(long organizer, List<Long> teamIds) {
        return tournament(organizer, teamIds, "Кубок");
    }

    long tournament(long organizer, List<Long> teamIds, String title) {
        long id = jdbc.sql(
                """
                INSERT INTO tournaments (organizer_id, title, tournament_type, players_per_team, planned_team_count)
                SELECT organizer_id, :title, 'CUP', 7, 4 FROM organizers WHERE user_id = :owner
                RETURNING tournament_id
                """).param("title", title).param("owner", organizer).query(Long.class).single();
        for (long team : teamIds) {
            jdbc.sql("INSERT INTO teams_tournaments (tournament_id, team_id) VALUES (:tournament, :team)")
                    .param("tournament", id).param("team", team).update();
        }
        return id;
    }

    void confirmDraw(long organizer, long tournamentId) {
        var draw = draws.start(organizer, tournamentId, Map.of());
        draws.confirm(organizer, tournamentId, draw.getId());
    }

    long attachStadium(long owner, long tournament, String title, StadiumWindow... windows) {
        var details = new StadiumDetails(title, "Казань", "Полевая 5", null);
        var command = new CreateTournamentStadiumCommand(details, List.of(windows));
        return stadiums.create(owner, tournament, command).getStadiumId();
    }

    long publishMatch(long tournament, long stadium, long firstTeam, long secondTeam, OffsetDateTime end) {
        return jdbc.sql(
                """
                INSERT INTO matches (tournament_id, stadium_id, first_team_id, second_team_id, start_time, end_time)
                VALUES (:tournament, :stadium, :first, :second, :start, :end)
                RETURNING match_id
                """).param("tournament", tournament).param("stadium", stadium)
                .param("first", firstTeam).param("second", secondTeam)
                .param("start", end.minusHours(1)).param("end", end).query(Long.class).single();
    }
}
