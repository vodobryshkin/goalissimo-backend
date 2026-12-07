package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.tournaments.application.dto.RescheduleMatchCommand;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.exception.ScheduleDraftException;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleDraftInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

@SpringBootTest
@Testcontainers
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentScheduleDraftPostgresTests {

    private static final Instant START = Instant.parse("2030-09-10T08:00:00Z");
    private static final Instant NEXT = START.plusSeconds(3600);
    private static final Instant END = NEXT.plusSeconds(3600);
    private static final StadiumWindow FIRST_HOUR = new StadiumWindow(START, NEXT);
    private static final StadiumWindow TWO_HOURS = new StadiumWindow(START, END);
    private static final String SHARED = "Стадион двух черновиков";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final TournamentScheduleFixture fixtures;
    private final TournamentScheduleInPort schedules;
    private final TournamentScheduleDraftInPort drafts;

    @Autowired
    TournamentScheduleDraftPostgresTests(
            JdbcClient jdbc, TournamentDrawInPort draws, TournamentStadiumsInPort stadiums,
            TournamentScheduleInPort schedules, TournamentScheduleDraftInPort drafts
    ) {
        this.fixtures = new TournamentScheduleFixture(jdbc, draws, stadiums);
        this.schedules = schedules;
        this.drafts = drafts;
    }

    @Test
    void publishes_a_moved_match_atomically_with_the_same_public_match_id() {
        // Arrange
        long owner = fixtures.organizer("schedule-draft-publish");
        final long tournament = cup(owner, fixtures.team("Север"), fixtures.team("Юг"));
        fixtures.attachStadium(owner, tournament, "Первая арена", FIRST_HOUR);
        long nextVenue = fixtures.attachStadium(owner, tournament, "Вторая арена", TWO_HOURS);
        var original = schedules.generate(owner, tournament, 60).getFirst();
        var draft = drafts.generateDraft(owner, tournament, 60);
        var beforeMove = draft.getMatches().getFirst();

        // Act
        var moved = drafts.move(owner, tournament, draft.getId(), beforeMove.getId(),
                new RescheduleMatchCommand(nextVenue, NEXT)).getMatches().getFirst();
        var publicBefore = schedules.list(owner, tournament).getFirst();
        var published = drafts.publish(owner, tournament, draft.getId()).getFirst();

        // Assert
        assertThat(moved.getPlacement().getStart()).isEqualTo(NEXT);
        assertThat(moved.getPlacement().getEnd()).isEqualTo(END);
        assertThat(publicBefore).usingRecursiveComparison().isEqualTo(original);
        assertThat(published.getId()).isEqualTo(original.getId());
        assertThat(published.getPlacement().getStadiumId()).isEqualTo(nextVenue);
        assertThat(published.getPlacement().getStart()).isEqualTo(NEXT);
        assertThatThrownBy(() -> drafts.get(owner, tournament))
                .isInstanceOf(ScheduleDraftException.class).hasMessage("SCHEDULE_DRAFT_NOT_FOUND");
    }

    @Test
    void checks_shared_stadium_and_team_collisions_without_changing_the_draft() {
        // Arrange
        long owner = fixtures.organizer("schedule-draft-booked");
        long team = fixtures.team("Общий участник");
        long first = cup(owner, team, fixtures.team("Хозяева"));
        long second = cup(owner, fixtures.team("Гости"), team);
        fixtures.attachStadium(owner, first, "Занятая арена", FIRST_HOUR);
        long booked = fixtures.attachStadium(owner, second, "Занятая арена", TWO_HOURS);
        long free = fixtures.attachStadium(owner, second, "Свободная арена", TWO_HOURS);
        schedules.generate(owner, first, 60);
        var draft = drafts.generateDraft(owner, second, 60);
        long match = draft.getMatches().getFirst().getId();

        // Act
        var stadiumConflict = org.assertj.core.api.Assertions.catchThrowable(() ->
                drafts.move(owner, second, draft.getId(), match, new RescheduleMatchCommand(booked, START)));
        var teamConflict = org.assertj.core.api.Assertions.catchThrowable(() ->
                drafts.move(owner, second, draft.getId(), match, new RescheduleMatchCommand(free, START)));
        var retained = drafts.get(owner, second);

        // Assert
        assertThat(stadiumConflict).isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_STADIUM_BUSY");
        assertThat(teamConflict).isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_TEAM_BUSY");
        assertThat(retained).usingRecursiveComparison().isEqualTo(draft);
    }

    @Test
    void revalidates_reservations_at_publication_and_keeps_the_losing_draft() {
        long firstOwner = fixtures.organizer("schedule-draft-winner");
        long secondOwner = fixtures.organizer("schedule-draft-loser");
        long first = cup(firstOwner, fixtures.team("Синие"), fixtures.team("Белые"));
        long second = cup(secondOwner, fixtures.team("Красные"), fixtures.team("Чёрные"));
        fixtures.attachStadium(firstOwner, first, SHARED, FIRST_HOUR);
        fixtures.attachStadium(secondOwner, second, SHARED, FIRST_HOUR);
        var winner = drafts.generateDraft(firstOwner, first, 60);
        var loser = drafts.generateDraft(secondOwner, second, 60);

        var published = drafts.publish(firstOwner, first, winner.getId());
        var conflict = org.assertj.core.api.Assertions.catchThrowable(() ->
                drafts.publish(secondOwner, second, loser.getId()));

        assertThat(conflict).isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_STADIUM_BUSY");
        assertThat(drafts.get(secondOwner, second)).usingRecursiveComparison().isEqualTo(loser);
        assertThat(schedules.list(secondOwner, second)).isEmpty();
        assertThat(schedules.list(firstOwner, first)).extracting(ScheduledMatch::getId)
                .containsExactly(published.getFirst().getId());
    }

    @Test
    void replaces_the_draft_and_rejects_publication_with_its_previous_id() {
        long owner = fixtures.organizer("schedule-draft-replace");
        final long tournament = cup(owner, fixtures.team("Первый"), fixtures.team("Второй"));
        fixtures.attachStadium(owner, tournament, "Арена повторного расчёта", TWO_HOURS);
        var earlier = drafts.generateDraft(owner, tournament, 60);

        var latest = drafts.generateDraft(owner, tournament, 50);

        assertThat(latest.getId()).isNotEqualTo(earlier.getId());
        assertThatThrownBy(() -> drafts.publish(owner, tournament, earlier.getId()))
                .isInstanceOf(ScheduleDraftException.class).hasMessage("SCHEDULE_DRAFT_STALE");
    }

    private long cup(long owner, long first, long second) {
        long tournament = fixtures.tournament(owner, List.of(first, second));
        fixtures.confirmDraw(owner, tournament);
        return tournament;
    }
}
