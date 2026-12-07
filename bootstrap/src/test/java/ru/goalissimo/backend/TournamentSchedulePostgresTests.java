package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

@SpringBootTest
@Testcontainers
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentSchedulePostgresTests {

    private static final Instant START = Instant.parse("2030-08-10T08:00:00Z");
    private static final Instant NEXT = START.plusSeconds(3600);
    private static final Instant END = NEXT.plusSeconds(3600);
    private static final StadiumWindow FIRST_HOUR = new StadiumWindow(START, NEXT);
    private static final String SHARED_STADIUM = "Общий стадион";
    private static final StadiumWindow TWO_HOURS = new StadiumWindow(START, END);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final JdbcClient jdbc;
    private final TransactionTemplate transactions;
    private final TournamentScheduleFixture fixtures;
    private final TournamentScheduleInPort schedules;

    @Autowired
    TournamentSchedulePostgresTests(
            JdbcClient jdbc, PlatformTransactionManager manager, TournamentScheduleInPort schedules,
            TournamentDrawInPort draws, TournamentStadiumsInPort stadiums
    ) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(manager);
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
        this.schedules = schedules;
    }

    @Test
    void rejects_an_overlapping_match_of_another_tournament_while_a_shared_venue_is_locked() throws Exception {
        // Arrange
        long firstOwner = fixtures.organizer("schedule-lock-owner-1");
        long secondOwner = fixtures.organizer("schedule-lock-owner-2");
        long first = cup(firstOwner, fixtures.team("Красные"), fixtures.team("Белые"));
        long second = cup(secondOwner, fixtures.team("Синие"), fixtures.team("Чёрные"));
        long stadium = fixtures.attachStadium(firstOwner, first, SHARED_STADIUM, FIRST_HOUR);
        long sameStadium = fixtures.attachStadium(secondOwner, second, SHARED_STADIUM, FIRST_HOUR);
        var generated = new CountDownLatch(1);

        // Act
        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstSchedule = executor.submit(() -> transactions.execute(status -> {
                var result = schedules.generate(firstOwner, first, 60);
                generated.countDown();
                Awaitility.await().atMost(Duration.ofSeconds(8)).until(this::stadiumHasLockWaiter);
                return result;
            }));
            assertThat(generated.await(8, TimeUnit.SECONDS)).isTrue();
            var secondSchedule = executor.submit(() -> schedules.generate(secondOwner, second, 60));

            // Assert
            assertThat(sameStadium).isEqualTo(stadium);
            assertThat(firstSchedule.get(12, TimeUnit.SECONDS)).hasSize(1);
            assertThatThrownBy(() -> secondSchedule.get(12, TimeUnit.SECONDS))
                    .hasRootCauseInstanceOf(ScheduleRulesException.class).hasRootCauseMessage("SCHEDULE_CONFLICT");
            assertThat(schedules.list(secondOwner, second)).isEmpty();
        }
    }

    @Test
    void places_a_shared_team_at_the_next_free_time_even_on_a_different_stadium() {
        long owner = fixtures.organizer("schedule-team-owner");
        long shared = fixtures.team("Одна команда двух кубков");
        long first = cup(owner, shared, fixtures.team("Соперник один"));
        long second = cup(owner, fixtures.team("Соперник два"), shared);
        fixtures.attachStadium(owner, first, "Первое поле", FIRST_HOUR);
        fixtures.attachStadium(owner, second, "Второе поле", TWO_HOURS);

        var busy = schedules.generate(owner, first, 60);
        var postponed = schedules.generate(owner, second, 60);

        assertThat(postponed).singleElement().satisfies(match ->
                assertThat(match.getPlacement().getStart()).isEqualTo(busy.getFirst().getPlacement().getEnd()));
    }

    @Test
    void preserves_match_identity_and_the_previous_schedule_after_a_failed_regeneration() {
        long owner = fixtures.organizer("schedule-repeat-owner");
        final long tournament = cup(owner, fixtures.team("Команда A"), fixtures.team("Команда B"));
        fixtures.attachStadium(owner, tournament, "Поле повторного расчёта", FIRST_HOUR);

        var saved = schedules.generate(owner, tournament, 60);
        var retry = schedules.generate(owner, tournament, 60);
        assertThatThrownBy(() -> schedules.generate(owner, tournament, 61))
                .isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_CONFLICT");
        var afterFailure = schedules.list(owner, tournament);

        assertThat(retry).extracting(ScheduledMatch::getId).containsExactly(saved.getFirst().getId());
        assertThat(afterFailure).usingRecursiveComparison().isEqualTo(saved);
    }

    @Test
    void recovers_matches_from_postgresql_in_a_new_application_instance() {
        long owner = fixtures.organizer("schedule-restart-owner");
        long tournament = cup(owner, fixtures.team("Гости"), fixtures.team("Хозяева"));
        fixtures.attachStadium(owner, tournament, "Поле после перезапуска", FIRST_HOUR);
        var saved = schedules.generate(owner, tournament, 60);

        try (var restarted = new SpringApplicationBuilder(GoalissimoApplication.class)
                .run("--server.port=0", "--spring.docker.compose.enabled=false",
                        "--spring.datasource.url=" + postgres.getJdbcUrl(),
                        "--spring.datasource.username=" + postgres.getUsername(),
                        "--spring.datasource.password=" + postgres.getPassword())) {
            var recovered = restarted.getBean(TournamentScheduleInPort.class).list(owner, tournament);

            assertThat(recovered).usingRecursiveComparison().isEqualTo(saved);
        }
    }

    @Test
    void allows_two_tournaments_to_use_the_same_stadium_in_adjacent_intervals() {
        long owner = fixtures.organizer("schedule-adjacent-owner");
        long first = cup(owner, fixtures.team("Север"), fixtures.team("Юг"));
        long second = cup(owner, fixtures.team("Запад"), fixtures.team("Восток"));
        fixtures.attachStadium(owner, first, "Поле смежных игр", FIRST_HOUR);
        fixtures.attachStadium(owner, second, "Поле смежных игр", TWO_HOURS);

        var earlier = schedules.generate(owner, first, 60);
        var later = schedules.generate(owner, second, 60);

        assertThat(later).singleElement().satisfies(match ->
                assertThat(match.getPlacement().getStart()).isEqualTo(earlier.getFirst().getPlacement().getEnd()));
    }

    private long cup(long owner, long first, long second) {
        long id = fixtures.tournament(owner, List.of(first, second));
        fixtures.confirmDraw(owner, id);
        return id;
    }

    private boolean stadiumHasLockWaiter() {
        return jdbc.sql(
                """
                SELECT EXISTS (SELECT FROM pg_stat_activity
                    WHERE wait_event_type = 'Lock' AND query LIKE '%FROM stadiums%FOR NO KEY UPDATE%')
                """).query(Boolean.class).single();
    }
}
