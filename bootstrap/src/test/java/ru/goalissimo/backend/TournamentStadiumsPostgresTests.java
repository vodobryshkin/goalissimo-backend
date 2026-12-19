package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentStadiumCommand;
import ru.goalissimo.backend.tournaments.application.exception.StadiumAccessException;
import ru.goalissimo.backend.tournaments.application.port.in.FindTournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

@SpringBootTest
@Testcontainers
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentStadiumsPostgresTests {

    private static final String CITY = "Казань";
    private static final String ADDRESS = "Поле, 1";
    private static final StadiumDetails DETAILS = new StadiumDetails("Арена", CITY, ADDRESS, 200);
    private static final Instant START = Instant.parse("2030-08-10T08:00:00Z");
    private static final StadiumWindow FIRST = new StadiumWindow(START, START.plusSeconds(3600));
    private static final StadiumWindow SECOND = new StadiumWindow(FIRST.getEnd(), START.plusSeconds(7200));

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final JdbcClient jdbc;
    private final TournamentStadiumsInPort stadiums;
    private final FindTournamentStadiumsInPort schedule;

    @Autowired
    TournamentStadiumsPostgresTests(
            JdbcClient jdbc, TournamentStadiumsInPort stadiums, FindTournamentStadiumsInPort schedule
    ) {
        this.jdbc = jdbc;
        this.stadiums = stadiums;
        this.schedule = schedule;
    }

    @Test
    void saves_adjacent_windows_and_publishes_the_same_stadium_to_scheduling() {
        long owner = organizer("venues-pg-owner");
        long tournament = tournament(owner);
        var details = new StadiumDetails("Смежная арена", CITY, ADDRESS, 200);
        var command = new CreateTournamentStadiumCommand(details, List.of(FIRST));

        var created = stadiums.create(owner, tournament, command);
        stadiums.addWindow(owner, tournament, created.getStadiumId(), SECOND);
        var repeated = stadiums.addWindow(owner, tournament, created.getStadiumId(), SECOND);
        var scheduled = schedule.findForScheduling(tournament);

        assertThat(repeated.getWindows()).usingRecursiveComparison().isEqualTo(List.of(FIRST, SECOND));
        assertThat(scheduled).usingRecursiveComparison().isEqualTo(List.of(repeated));
    }

    @Test
    void shares_the_stadium_id_but_keeps_each_tournaments_availability_separate() {
        final long owner = organizer("venues-pg-shared-one");
        final long other = organizer("venues-pg-shared-two");
        final long tournament = tournament(owner);
        final long otherTournament = tournament(other);
        var spelling = new StadiumDetails(" АРЕНА ", "КАЗАНЬ", "ПОЛЕ, 1", 999);

        final var first = stadiums.create(owner, tournament, new CreateTournamentStadiumCommand(DETAILS, List.of(FIRST)));
        final var second = stadiums.create(
                other, otherTournament, new CreateTournamentStadiumCommand(spelling, List.of(SECOND)));

        assertThat(second.getStadiumId()).isEqualTo(first.getStadiumId());
        assertThat(second.getDetails().getCapacity()).isEqualTo(DETAILS.getCapacity());
        assertThat(second.getWindows()).usingRecursiveComparison().isEqualTo(List.of(SECOND));
        assertThat(schedule.findForScheduling(tournament).getFirst().getWindows())
                .usingRecursiveComparison().isEqualTo(List.of(FIRST));
        assertThatThrownBy(() -> stadiums.addWindow(other, tournament, first.getStadiumId(), SECOND))
                .isInstanceOf(TournamentOrganizerMismatchException.class);
        assertThatThrownBy(() -> stadiums.update(other, otherTournament, first.getStadiumId(), DETAILS))
                .isInstanceOf(StadiumAccessException.class).hasMessage("STADIUM_OWNER_REQUIRED");
    }

    @Test
    void rolls_back_the_stadium_and_first_window_if_postgresql_rejects_a_later_window() {
        long owner = organizer("venues-pg-rollback");
        long tournament = tournament(owner);
        var details = new StadiumDetails("Поле при отказе", CITY, ADDRESS, null);
        var outOfRange = Instant.parse("+500000-01-01T08:00:00Z");
        var windows = List.of(FIRST, new StadiumWindow(outOfRange, outOfRange.plusSeconds(3600)));
        var command = new CreateTournamentStadiumCommand(details, windows);

        assertThatThrownBy(() -> stadiums.create(owner, tournament, command)).isInstanceOf(DataAccessException.class);

        assertThat(schedule.findForScheduling(tournament)).isEmpty();
        assertThat(jdbc.sql("SELECT count(*) FROM stadiums WHERE title = 'Поле при отказе'")
                .query(Long.class).single()).isZero();
    }

    @Test
    void owner_updates_details_without_changing_windows_and_cannot_duplicate_another_stadium() {
        final long owner = organizer("venues-pg-edit");
        final long tournament = tournament(owner);
        var editDetails = new StadiumDetails("Арена для правок", CITY, ADDRESS, 300);
        final var created = stadiums.create(owner, tournament,
                new CreateTournamentStadiumCommand(editDetails, List.of(FIRST)));
        var updatedDetails = new StadiumDetails("Новая арена", CITY, "Поле, 2", null);
        stadiums.create(owner, tournament, new CreateTournamentStadiumCommand(
                new StadiumDetails("Занятая арена", CITY, ADDRESS, null), List.of()));

        var updated = stadiums.update(owner, tournament, created.getStadiumId(), updatedDetails);

        assertThat(updated.getDetails()).usingRecursiveComparison().isEqualTo(updatedDetails);
        assertThat(updated.getWindows()).usingRecursiveComparison().isEqualTo(List.of(FIRST));
        assertThatThrownBy(() -> stadiums.update(owner, tournament, created.getStadiumId(),
                new StadiumDetails("Занятая арена", CITY, ADDRESS, null)))
                .isInstanceOf(StadiumAccessException.class).hasMessage("STADIUM_IDENTITY_CONFLICT");
    }

    @Test
    void changes_only_the_selected_composite_key_even_on_a_shared_stadium() {
        long owner = organizer("venues-pg-window");
        long tournament = tournament(owner);
        long other = tournament(owner);
        var sharingStart = new StadiumWindow(START, SECOND.getEnd());
        var command = new CreateTournamentStadiumCommand(DETAILS, List.of(FIRST, SECOND, sharingStart));
        long stadium = stadiums.create(owner, tournament, command).getStadiumId();
        stadiums.create(owner, other, command);

        var merged = stadiums.changeWindow(owner, tournament, stadium, FIRST, SECOND);
        var deleted = stadiums.changeWindow(owner, tournament, stadium, SECOND, null);

        assertThat(merged.getWindows()).usingRecursiveComparison().isEqualTo(List.of(sharingStart, SECOND));
        assertThat(deleted.getWindows()).usingRecursiveComparison().isEqualTo(List.of(sharingStart));
        assertThat(schedule.findForScheduling(other).getFirst().getWindows())
                .usingRecursiveComparison().isEqualTo(List.of(FIRST, sharingStart, SECOND));
    }

    private long organizer(String name) {
        long userId = jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, 'unused') RETURNING user_id")
                .param("name", name).query(Long.class).single();
        jdbc.sql("INSERT INTO organizers (user_id) VALUES (:userId)").param("userId", userId).update();
        return userId;
    }

    private long tournament(long owner) {
        return jdbc.sql(
                """
                INSERT INTO tournaments (organizer_id, title, tournament_type, players_per_team, planned_team_count)
                SELECT organizer_id, 'Кубок', 'CUP', 7, 8 FROM organizers WHERE user_id = :owner
                RETURNING tournament_id
                """).param("owner", owner).query(Long.class).single();
    }
}
