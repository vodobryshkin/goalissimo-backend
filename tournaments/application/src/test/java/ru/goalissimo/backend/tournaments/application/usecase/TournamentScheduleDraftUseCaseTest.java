package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.tournaments.application.dto.RescheduleMatchCommand;
import ru.goalissimo.backend.tournaments.application.dto.ScheduleDraft;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.exception.ScheduleDraftException;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleDraftOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleOutPort;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException;
import ru.goalissimo.backend.tournaments.domain.model.MatchPair;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.domain.model.ScheduleVenue;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentScheduleDraftUseCaseTest {

    private static final long OWNER = 2;
    private static final long TOURNAMENT = 4;
    private static final long DRAFT = 5;
    private static final long STADIUM = 6;
    private static final long MATCH = 10;
    private static final Instant START = Instant.parse("2030-08-10T08:00:00Z");
    private static final Instant NEXT = START.plusSeconds(3600);
    private static final Instant END = NEXT.plusSeconds(3600);
    private static final MatchPair PAIR = new MatchPair(1, 2);
    private static final MatchPlacement FIRST = new MatchPlacement(PAIR, STADIUM, START, NEXT);
    private static final ScheduledMatch MATCH_VIEW = new ScheduledMatch(
            MATCH, FIRST, "Север", "Юг", new StadiumDetails("Поле", "Казань", "Парковая 5", null));
    private static final ScheduleDraft CURRENT = new ScheduleDraft(DRAFT, List.of(MATCH_VIEW));
    private static final List<Long> TEAMS = List.of(1L, 2L);
    private static final List<Long> STADIUMS = List.of(STADIUM);

    private final TournamentScheduleUseCase schedule = mock(TournamentScheduleUseCase.class);
    private final TournamentScheduleOutPort published = mock(TournamentScheduleOutPort.class);
    private final TournamentScheduleDraftOutPort drafts = mock(TournamentScheduleDraftOutPort.class);
    private final TournamentScheduleDraftUseCase useCase = new TournamentScheduleDraftUseCase(
            schedule, published, drafts);

    @Test
    void creates_a_draft_without_changing_the_public_schedule() {
        when(schedule.plan(TOURNAMENT, 60)).thenReturn(List.of(FIRST));
        when(drafts.find(TOURNAMENT)).thenReturn(Optional.of(CURRENT));

        var draft = useCase.generateDraft(OWNER, TOURNAMENT, 60);

        var order = inOrder(schedule, drafts);
        order.verify(schedule).requireOwner(OWNER, TOURNAMENT, true);
        order.verify(schedule).plan(TOURNAMENT, 60);
        order.verify(drafts).replace(TOURNAMENT, List.of(FIRST));
        assertThat(draft).isSameAs(CURRENT);
        verifyNoInteractions(published);
    }

    @Test
    void moves_the_match_and_keeps_its_duration_at_an_adjacent_time() {
        ready();
        var prior = new MatchPlacement(new MatchPair(7, 8), STADIUM, START, NEXT);
        when(published.findOccupied(TOURNAMENT, TEAMS, STADIUMS)).thenReturn(List.of(prior));
        var command = new RescheduleMatchCommand(STADIUM, NEXT);

        var result = useCase.move(OWNER, TOURNAMENT, DRAFT, MATCH, command);

        var order = inOrder(published, drafts);
        order.verify(published).findOccupied(TOURNAMENT, TEAMS, STADIUMS);
        order.verify(drafts).move(eq(DRAFT), eq(MATCH),
                argThat(match -> match.getStart().equals(NEXT) && match.getEnd().equals(END)));
        assertThat(result).isSameAs(CURRENT);
    }

    @Test
    void rejects_a_stadium_that_is_already_booked() {
        ready();
        var prior = new MatchPlacement(new MatchPair(7, 8), STADIUM, NEXT, END);
        when(published.findOccupied(TOURNAMENT, TEAMS, STADIUMS)).thenReturn(List.of(prior));
        var command = new RescheduleMatchCommand(STADIUM, NEXT);

        assertThatThrownBy(() -> useCase.move(OWNER, TOURNAMENT, DRAFT, MATCH, command))
                .isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_STADIUM_BUSY");
    }

    @Test
    void rejects_a_team_that_is_already_booked_on_a_different_stadium() {
        ready();
        var prior = new MatchPlacement(new MatchPair(8, 1), 99, NEXT, END);
        when(published.findOccupied(TOURNAMENT, TEAMS, STADIUMS)).thenReturn(List.of(prior));
        var command = new RescheduleMatchCommand(STADIUM, NEXT);

        assertThatThrownBy(() -> useCase.move(OWNER, TOURNAMENT, DRAFT, MATCH, command))
                .isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_TEAM_BUSY");
    }

    @Test
    void refuses_a_move_outside_the_stadium_window() {
        ready();
        var command = new RescheduleMatchCommand(STADIUM, END);

        assertThatThrownBy(() -> useCase.move(OWNER, TOURNAMENT, DRAFT, MATCH, command))
                .isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_OUTSIDE_STADIUM_WINDOW");
    }

    @Test
    void publication_rechecks_bookings_after_locking_then_saves_and_consumes_the_draft() {
        ready();
        when(published.findAll(TOURNAMENT)).thenReturn(List.of(MATCH_VIEW));

        var result = useCase.publish(OWNER, TOURNAMENT, DRAFT);

        var order = inOrder(published, drafts);
        order.verify(published).lockResources(TEAMS, STADIUMS);
        order.verify(published).findOccupied(TOURNAMENT, TEAMS, STADIUMS);
        order.verify(published).save(TOURNAMENT, List.of(FIRST));
        order.verify(drafts).remove(DRAFT);
        assertThat(result).containsExactly(MATCH_VIEW);
    }

    @Test
    void refuses_a_stale_draft_before_touching_the_published_schedule() {
        when(drafts.find(TOURNAMENT)).thenReturn(Optional.of(CURRENT));

        assertThatThrownBy(() -> useCase.publish(OWNER, TOURNAMENT, DRAFT + 1))
                .isInstanceOf(ScheduleDraftException.class).hasMessage("SCHEDULE_DRAFT_STALE");
        verifyNoInteractions(published);
    }

    private void ready() {
        when(drafts.find(TOURNAMENT)).thenReturn(Optional.of(CURRENT));
        when(schedule.venues(TOURNAMENT)).thenReturn(List.of(
                new ScheduleVenue(STADIUM, List.of(new StadiumWindow(START, END)))));
    }
}
