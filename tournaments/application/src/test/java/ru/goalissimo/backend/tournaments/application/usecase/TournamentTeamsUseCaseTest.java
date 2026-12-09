package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.doThrow;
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
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeamsResult;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentAlreadyStartedException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

// Проверяем результат сценария и порядок чтения и сохранения через исходящий порт.
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentTeamsUseCaseTest {

    private static final long USER_ID = 19L;
    private static final long ORGANIZER_ID = 42L;
    private static final long TOURNAMENT_ID = 57L;
    private static final TournamentTeam NORTH = new TournamentTeam(12L, "Север");
    private static final TournamentTeam SOUTH = new TournamentTeam(23L, "Юг");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-04-10T12:00:00Z"), ZoneOffset.UTC);

    private final FindOrganizerOutPort organizers = mock(FindOrganizerOutPort.class);
    private final TournamentTeamsOutPort teams = mock(TournamentTeamsOutPort.class);
    private final TournamentTeamsInPort useCase = new TournamentTeamsUseCase(organizers, teams, CLOCK);

    @Test
    void lists_participants_and_available_teams_before_start() {
        var upcoming = tournament(LocalDate.now(CLOCK).plusDays(1));
        var selection = new TournamentTeamsResult(List.of(NORTH), List.of(SOUTH));
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID));
        when(teams.findTournament(TOURNAMENT_ID)).thenReturn(Optional.of(upcoming));
        when(teams.findSelection(TOURNAMENT_ID)).thenReturn(selection);

        var result = useCase.list(USER_ID, TOURNAMENT_ID);

        assertThat(result).isEqualTo(selection);
    }

    @Test
    void lists_only_participants_once_the_tournament_has_started() {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID));
        when(teams.findTournament(TOURNAMENT_ID)).thenReturn(Optional.of(tournament(LocalDate.now(CLOCK))));
        when(teams.findParticipants(TOURNAMENT_ID)).thenReturn(List.of(NORTH));

        var result = useCase.list(USER_ID, TOURNAMENT_ID);

        assertThat(result).isEqualTo(new TournamentTeamsResult(List.of(NORTH), List.of()));
        Mockito.verify(teams).findTournament(TOURNAMENT_ID);
        Mockito.verify(teams).findParticipants(TOURNAMENT_ID);
        Mockito.verifyNoMoreInteractions(teams);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "2027-04-11")
    void adds_a_team_before_start_and_returns_the_updated_roster(LocalDate startDate) {
        prepareAddition(startDate);
        when(teams.findParticipants(TOURNAMENT_ID)).thenReturn(List.of(NORTH, SOUTH));

        var result = useCase.add(USER_ID, TOURNAMENT_ID, SOUTH.getId());

        var order = Mockito.inOrder(teams);
        order.verify(teams).findTournamentForUpdate(TOURNAMENT_ID);
        order.verify(teams).isDrawConfirmed(TOURNAMENT_ID);
        order.verify(teams).addParticipantIfAbsent(TOURNAMENT_ID, SOUTH.getId());
        order.verify(teams).findParticipants(TOURNAMENT_ID);
        assertThat(result).containsExactly(NORTH, SOUTH);
    }

    @Test
    void retrying_an_addition_returns_the_current_roster() {
        prepareAddition(null);
        when(teams.findParticipants(TOURNAMENT_ID)).thenReturn(List.of(SOUTH)).thenReturn(List.of(NORTH, SOUTH));
        useCase.add(USER_ID, TOURNAMENT_ID, SOUTH.getId());

        var result = useCase.add(USER_ID, TOURNAMENT_ID, SOUTH.getId());

        assertThat(result).containsExactly(NORTH, SOUTH);
        Mockito.verify(teams, Mockito.times(2)).addParticipantIfAbsent(TOURNAMENT_ID, SOUTH.getId());
    }

    @Test
    void rejects_addition_after_start_before_contacting_the_membership_store() {
        prepareAddition(LocalDate.now(CLOCK));

        var failure = catchThrowable(() -> useCase.add(USER_ID, TOURNAMENT_ID, SOUTH.getId()));

        assertThat(failure).isExactlyInstanceOf(TournamentAlreadyStartedException.class);
        Mockito.verify(teams).findTournamentForUpdate(TOURNAMENT_ID);
        Mockito.verifyNoMoreInteractions(teams);
    }

    @Test
    void refuses_to_list_another_organizers_teams() {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID + 1));
        when(teams.findTournament(TOURNAMENT_ID)).thenReturn(Optional.of(tournament(null)));

        var failure = catchThrowable(() -> useCase.list(USER_ID, TOURNAMENT_ID));

        assertThat(failure).isExactlyInstanceOf(TournamentOrganizerMismatchException.class);
        Mockito.verify(teams).findTournament(TOURNAMENT_ID);
        Mockito.verifyNoMoreInteractions(teams);
    }

    @Test
    void refuses_to_add_a_team_to_another_organizers_tournament() {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID + 1));
        when(teams.findTournamentForUpdate(TOURNAMENT_ID)).thenReturn(Optional.of(tournament(null)));

        var failure = catchThrowable(() -> useCase.add(USER_ID, TOURNAMENT_ID, SOUTH.getId()));

        assertThat(failure).isExactlyInstanceOf(TournamentOrganizerMismatchException.class);
        Mockito.verify(teams).findTournamentForUpdate(TOURNAMENT_ID);
        Mockito.verifyNoMoreInteractions(teams);
    }

    @Test
    void refuses_to_list_teams_without_an_organizer_profile() {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.empty());

        var failure = catchThrowable(() -> useCase.list(USER_ID, TOURNAMENT_ID));

        assertThat(failure).isExactlyInstanceOf(OrganizerProfileNotFoundException.class);
        Mockito.verifyNoInteractions(teams);
    }

    @Test
    void rejects_listing_teams_for_a_missing_tournament() {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID));
        when(teams.findTournament(TOURNAMENT_ID)).thenReturn(Optional.empty());

        var failure = catchThrowable(() -> useCase.list(USER_ID, TOURNAMENT_ID));

        assertThat(failure).isExactlyInstanceOf(TournamentNotFoundException.class).hasMessage("TOURNAMENT_NOT_FOUND");
    }

    @Test
    void rejects_adding_a_team_to_a_missing_tournament() {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID));
        when(teams.findTournamentForUpdate(TOURNAMENT_ID)).thenReturn(Optional.empty());

        var failure = catchThrowable(() -> useCase.add(USER_ID, TOURNAMENT_ID, SOUTH.getId()));

        assertThat(failure).isExactlyInstanceOf(TournamentNotFoundException.class).hasMessage("TOURNAMENT_NOT_FOUND");
        Mockito.verify(teams).findTournamentForUpdate(TOURNAMENT_ID);
        Mockito.verifyNoMoreInteractions(teams);
    }

    @Test
    void rejects_adding_a_missing_team_without_returning_a_roster() {
        prepareAddition(null);
        doThrow(new TournamentTeamNotFoundException()).when(teams).addParticipantIfAbsent(TOURNAMENT_ID, SOUTH.getId());

        var failure = catchThrowable(() -> useCase.add(USER_ID, TOURNAMENT_ID, SOUTH.getId()));

        assertThat(failure).isExactlyInstanceOf(TournamentTeamNotFoundException.class).hasMessage("TEAM_NOT_FOUND");
        Mockito.verify(teams).findTournamentForUpdate(TOURNAMENT_ID);
        Mockito.verify(teams).isDrawConfirmed(TOURNAMENT_ID);
        Mockito.verify(teams).addParticipantIfAbsent(TOURNAMENT_ID, SOUTH.getId());
        Mockito.verifyNoMoreInteractions(teams);
    }

    private void prepareAddition(LocalDate startDate) {
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID));
        when(teams.findTournamentForUpdate(TOURNAMENT_ID)).thenReturn(Optional.of(tournament(startDate)));
    }

    private static Tournament tournament(LocalDate startDate) {
        return new Tournament(ORGANIZER_ID, "Весенний турнир", null, 7, 16,
                TournamentFormat.CUP, null, startDate);
    }
}
