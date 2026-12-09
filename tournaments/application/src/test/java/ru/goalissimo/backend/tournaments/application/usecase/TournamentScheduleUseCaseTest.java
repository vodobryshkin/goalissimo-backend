package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.tournaments.application.dto.DrawPhase;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;
import ru.goalissimo.backend.tournaments.application.exception.ScheduleAccessException;
import ru.goalissimo.backend.tournaments.application.port.in.FindConfirmedTournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.FindTournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;
import ru.goalissimo.backend.tournaments.domain.model.MatchPair;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;
import ru.goalissimo.backend.tournaments.domain.service.SchedulePlanner;

@SuppressWarnings({"PMD.ExcessiveImports", "PMD.UnitTestContainsTooManyAsserts"})
class TournamentScheduleUseCaseTest {

    private static final long USER = 5;
    private static final long TOURNAMENT = 10;
    private static final Instant START = Instant.parse("2030-08-10T08:00:00Z");
    private static final Instant MIDDLE = START.plusSeconds(3600);
    private static final Instant END = MIDDLE.plusSeconds(3600);
    private static final List<Long> TEAMS = List.of(1L, 2L);
    private static final List<Long> STADIUMS = List.of(9L);
    private static final Tournament CUP = new Tournament(2, "Кубок", null, 7, 2, TournamentFormat.CUP, null, null);
    private static final StadiumDetails DETAILS = new StadiumDetails("Арена", "Казань", "Парковая 1", null);

    private final FindOrganizerOutPort organizers = mock(FindOrganizerOutPort.class);
    private final TournamentTeamsOutPort tournaments = mock(TournamentTeamsOutPort.class);
    private final FindConfirmedTournamentDrawInPort draws = mock(FindConfirmedTournamentDrawInPort.class);
    private final FindTournamentStadiumsInPort venues = mock(FindTournamentStadiumsInPort.class);
    private final TournamentScheduleOutPort matches = mock(TournamentScheduleOutPort.class);
    private final TournamentScheduleUseCase useCase = new TournamentScheduleUseCase(
            organizers, tournaments, draws, venues, matches, new SchedulePlanner());

    @Test
    void locks_shared_resources_before_reading_bookings_and_saving() {
        // Arrange
        readyToSchedule();
        var occupied = List.of(new MatchPlacement(new MatchPair(7, 8), 9, START, MIDDLE));
        when(matches.findOccupied(TOURNAMENT, TEAMS, STADIUMS)).thenReturn(occupied);

        // Act
        var result = useCase.generate(USER, TOURNAMENT, 60);

        // Assert
        var order = inOrder(tournaments, matches);
        order.verify(tournaments).findTournamentForUpdate(TOURNAMENT);
        order.verify(matches).lockResources(TEAMS, STADIUMS);
        order.verify(matches).findOccupied(TOURNAMENT, TEAMS, STADIUMS);
        order.verify(matches).save(eq(TOURNAMENT), argThat(placements ->
                placements.size() == 1 && placements.getFirst().getStart().equals(MIDDLE)));
        assertThat(result).isEmpty();
    }

    @Test
    void keeps_previous_schedule_when_the_windows_cannot_fit_the_requested_duration() {
        readyToSchedule();

        assertThatThrownBy(() -> useCase.generate(USER, TOURNAMENT, 121))
                .isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_CONFLICT");

        verify(matches, never()).save(eq(TOURNAMENT), org.mockito.ArgumentMatchers.anyList());
    }

    @Test
    void denies_generation_to_a_foreign_organizer_before_reading_draw_or_windows() {
        when(organizers.findIdByUserId(USER)).thenReturn(Optional.of(45L));
        when(tournaments.findTournamentForUpdate(TOURNAMENT)).thenReturn(Optional.of(CUP));

        assertThatThrownBy(() -> useCase.generate(USER, TOURNAMENT, 60))
                .isInstanceOf(TournamentOrganizerMismatchException.class);

        verifyNoInteractions(draws, venues, matches);
    }

    @Test
    void requires_a_confirmed_draw_before_allocating_resources() {
        lockOwnedTournament();

        assertThatThrownBy(() -> useCase.generate(USER, TOURNAMENT, 60))
                .isInstanceOf(ScheduleAccessException.class).hasMessage("SCHEDULE_DRAW_REQUIRED");

        verifyNoInteractions(venues, matches);
    }

    @Test
    void returns_an_empty_list_to_a_participant_before_generation() {
        when(tournaments.findTournament(TOURNAMENT)).thenReturn(Optional.of(CUP));
        when(matches.isParticipant(TOURNAMENT, USER)).thenReturn(true);

        var result = useCase.list(USER, TOURNAMENT);

        assertThat(result).isEmpty();
    }

    @Test
    void denies_reading_to_non_participants_and_foreign_organizers() {
        when(tournaments.findTournament(TOURNAMENT)).thenReturn(Optional.of(CUP));
        when(organizers.findIdByUserId(USER)).thenReturn(Optional.of(45L));

        assertThatThrownBy(() -> useCase.list(USER, TOURNAMENT))
                .isInstanceOf(ScheduleAccessException.class).hasMessage("SCHEDULE_ACCESS_DENIED");

        verify(matches, never()).findAll(TOURNAMENT);
    }

    private void lockOwnedTournament() {
        when(organizers.findIdByUserId(USER)).thenReturn(Optional.of(2L));
        when(tournaments.findTournamentForUpdate(TOURNAMENT)).thenReturn(Optional.of(CUP));
    }

    private void readyToSchedule() {
        lockOwnedTournament();
        var layout = new DrawLayout(TournamentFormat.CUP, List.of(), List.of(TEAMS), List.of());
        when(draws.findConfirmed(TOURNAMENT)).thenReturn(Optional.of(
                new DrawSnapshot(1, TOURNAMENT, 2, DrawPhase.CONFIRMED, List.of(), layout)));
        when(venues.findForScheduling(TOURNAMENT)).thenReturn(List.of(
                new TournamentStadium(9, DETAILS, List.of(new StadiumWindow(START, END)))));
    }
}
