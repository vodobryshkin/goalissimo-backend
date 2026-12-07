package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotParticipatingException;
import ru.goalissimo.backend.tournaments.application.port.in.RemoveTournamentTeamInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.RemoveTournamentTeamOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentAlreadyStartedException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

// Для каждого сценария проверяем итог операции и вызовы хранилища.
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class RemoveTournamentTeamUseCaseTest {

    private static final long USER_ID = 19L;
    private static final long ORGANIZER_ID = 42L;
    private static final long TOURNAMENT_ID = 57L;
    private static final long REMOVED_TEAM_ID = 12L;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-04-10T12:00:00Z"), ZoneOffset.UTC);

    private final FindOrganizerOutPort organizers = mock(FindOrganizerOutPort.class);
    private final TournamentTeamsOutPort teams = mock(TournamentTeamsOutPort.class);
    private final RemoveTournamentTeamOutPort removals = mock(RemoveTournamentTeamOutPort.class);
    private final RemoveTournamentTeamInPort useCase = new RemoveTournamentTeamUseCase(organizers, teams, removals, CLOCK);

    @ParameterizedTest
    @CsvSource({", true", "2027-04-11, false"})
    void removes_the_membership_and_returns_the_roster_even_if_it_is_empty(LocalDate startDate, boolean lastTeam) {
        prepareRemoval(startDate);
        List<TournamentTeam> updated = lastTeam ? List.of() : List.of(new TournamentTeam(23L, "Юг"));
        when(removals.removeParticipant(TOURNAMENT_ID, REMOVED_TEAM_ID)).thenReturn(true);
        when(teams.findParticipants(TOURNAMENT_ID)).thenReturn(updated);

        var result = useCase.remove(USER_ID, TOURNAMENT_ID, REMOVED_TEAM_ID);

        var order = Mockito.inOrder(teams, removals);
        order.verify(teams).findTournamentForUpdate(TOURNAMENT_ID);
        order.verify(teams).isDrawConfirmed(TOURNAMENT_ID);
        order.verify(removals).removeParticipant(TOURNAMENT_ID, REMOVED_TEAM_ID);
        order.verify(teams).findParticipants(TOURNAMENT_ID);
        assertThat(result).containsExactlyElementsOf(updated);
    }

    @Test
    void rejects_removal_when_the_team_does_not_participate_in_the_tournament() {
        prepareRemoval(LocalDate.now(CLOCK).plusDays(1));
        when(removals.removeParticipant(TOURNAMENT_ID, REMOVED_TEAM_ID)).thenReturn(false);

        var failure = catchThrowable(() -> useCase.remove(USER_ID, TOURNAMENT_ID, REMOVED_TEAM_ID));

        assertThat(failure).isExactlyInstanceOf(TournamentTeamNotParticipatingException.class)
                .hasMessage("TEAM_NOT_IN_TOURNAMENT");
        Mockito.verify(teams).findTournamentForUpdate(TOURNAMENT_ID);
        Mockito.verify(teams).isDrawConfirmed(TOURNAMENT_ID);
        Mockito.verifyNoMoreInteractions(teams);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-04-10", "2027-04-09"})
    void rejects_removal_on_or_after_the_start_date(LocalDate startDate) {
        prepareRemoval(startDate);

        var failure = catchThrowable(() -> useCase.remove(USER_ID, TOURNAMENT_ID, REMOVED_TEAM_ID));

        assertThat(failure).isExactlyInstanceOf(TournamentAlreadyStartedException.class);
        Mockito.verifyNoInteractions(removals);
    }

    @Test
    void rejects_removal_by_another_organizer() {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID + 1));
        when(teams.findTournamentForUpdate(TOURNAMENT_ID)).thenReturn(Optional.of(tournament(null)));

        var failure = catchThrowable(() -> useCase.remove(USER_ID, TOURNAMENT_ID, REMOVED_TEAM_ID));

        assertThat(failure).isExactlyInstanceOf(TournamentOrganizerMismatchException.class);
        Mockito.verifyNoInteractions(removals);
    }

    @Test
    void rejects_removal_from_a_missing_tournament() {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID));
        when(teams.findTournamentForUpdate(TOURNAMENT_ID)).thenReturn(Optional.empty());

        var failure = catchThrowable(() -> useCase.remove(USER_ID, TOURNAMENT_ID, REMOVED_TEAM_ID));

        assertThat(failure).isExactlyInstanceOf(TournamentNotFoundException.class);
        Mockito.verifyNoInteractions(removals);
    }

    @Test
    void rejects_removal_without_an_organizer_profile() {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.empty());

        var failure = catchThrowable(() -> useCase.remove(USER_ID, TOURNAMENT_ID, REMOVED_TEAM_ID));

        assertThat(failure).isExactlyInstanceOf(OrganizerProfileNotFoundException.class);
        Mockito.verifyNoInteractions(teams, removals);
    }

    private void prepareRemoval(LocalDate startDate) {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID));
        when(teams.findTournamentForUpdate(TOURNAMENT_ID)).thenReturn(Optional.of(tournament(startDate)));
    }

    private static Tournament tournament(LocalDate startDate) {
        return new Tournament(ORGANIZER_ID, "Весенний турнир", null, 7, 16,
                TournamentFormat.CUP, null, startDate);
    }
}
