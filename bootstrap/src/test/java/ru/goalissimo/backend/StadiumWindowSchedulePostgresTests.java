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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleDraftInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

@SpringBootTest
@Testcontainers
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class StadiumWindowSchedulePostgresTests {

    private static final Instant START = Instant.parse("2030-09-10T08:00:00Z");
    private static final Instant NEXT = START.plusSeconds(3600);
    private static final Instant END = NEXT.plusSeconds(3600);
    private static final StadiumWindow FIRST_HOUR = new StadiumWindow(START, NEXT);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final TournamentStadiumsInPort stadiums;
    private final JdbcClient jdbc;
    private final TransactionTemplate transactions;
    private final TournamentScheduleFixture fixtures;
    private final TournamentScheduleInPort schedules;
    private final TournamentScheduleDraftInPort drafts;

    @Autowired
    StadiumWindowSchedulePostgresTests(
            JdbcClient jdbc, TournamentDrawInPort draws, TournamentStadiumsInPort stadiums,
            TournamentScheduleInPort schedules, TournamentScheduleDraftInPort drafts, PlatformTransactionManager manager
    ) {
        this.stadiums = stadiums;
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(manager);
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
        this.schedules = schedules;
        this.drafts = drafts;
    }

    @Test
    void regenerates_inside_the_moved_window_and_retains_the_outdated_draft_after_refusal() {
        long owner = fixtures.organizer("draft-change-window");
        long tournament = cup(owner, fixtures.team("Левые"), fixtures.team("Правые"));
        long stadium = fixtures.attachStadium(owner, tournament, "Перенос окна", FIRST_HOUR);
        var draft = drafts.generateDraft(owner, tournament, 60);

        stadiums.changeWindow(owner, tournament, stadium, FIRST_HOUR, new StadiumWindow(NEXT, END));
        var conflict = org.assertj.core.api.Assertions.catchThrowable(() -> drafts.publish(owner, tournament,
                draft.getId()));
        var regenerated = schedules.generate(owner, tournament, 60);

        assertThat(conflict).hasMessage("SCHEDULE_OUTSIDE_STADIUM_WINDOW");
        assertThat(drafts.get(owner, tournament)).usingRecursiveComparison().isEqualTo(draft);
        assertThat(regenerated.getFirst().getPlacement().getStart()).isEqualTo(NEXT);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void serializes_publication_and_window_removal_in_either_order(boolean publishFirst) throws Exception {
        // Arrange
        long owner = fixtures.organizer("draft-window-race-" + publishFirst);
        long tournament = cup(owner, fixtures.team("Гости"), fixtures.team("Хозяева"));
        long stadium = fixtures.attachStadium(owner, tournament, "Арена " + publishFirst, FIRST_HOUR);
        long draft = drafts.generateDraft(owner, tournament, 60).getId();
        Runnable publish = () -> drafts.publish(owner, tournament, draft);
        Runnable remove = () -> stadiums.changeWindow(owner, tournament, stadium, FIRST_HOUR, null);
        var ready = new CountDownLatch(1);

        // Act
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> transactions.executeWithoutResult(status -> {
                (publishFirst ? publish : remove).run();
                int holder = jdbc.sql("SELECT pg_backend_pid()").query(Integer.class).single();
                ready.countDown();
                Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> blocksAnotherTransaction(holder));
            }));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            var second = workers.submit(publishFirst ? remove : publish);
            first.get(15, TimeUnit.SECONDS);

            // Assert
            assertThatThrownBy(() -> second.get(15, TimeUnit.SECONDS)).hasRootCauseMessage(
                    publishFirst ? "PUBLISHED_MATCH_OUTSIDE_WINDOW" : "SCHEDULE_OUTSIDE_STADIUM_WINDOW");
            assertThat(stadiums.list(owner, tournament).getFirst().getWindows()).hasSize(publishFirst ? 1 : 0);
            assertThat(schedules.list(owner, tournament)).hasSize(publishFirst ? 1 : 0);
        }
    }

    private boolean blocksAnotherTransaction(int holder) {
        return jdbc.sql("SELECT EXISTS (SELECT FROM pg_stat_activity WHERE :holder = ANY(pg_blocking_pids(pid)))")
                .param("holder", holder).query(Boolean.class).single();
    }

    private long cup(long owner, long first, long second) {
        long tournament = fixtures.tournament(owner, List.of(first, second));
        fixtures.confirmDraw(owner, tournament);
        return tournament;
    }
}
