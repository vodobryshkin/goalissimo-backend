package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import ru.goalissimo.backend.tournaments.application.dto.TournamentApplicationResult;
import ru.goalissimo.backend.tournaments.application.exception.TournamentApplicationForbiddenException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.SubmitTournamentApplicationInPort;
import ru.goalissimo.backend.tournaments.application.port.out.SubmitTournamentApplicationOutPort;

// Проверяем ответ сценария и вызовы порта сохранения заявки.
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class SubmitTournamentApplicationUseCaseTest {

    private static final long USER_ID = 19L;
    private static final long TOURNAMENT_ID = 57L;
    private static final long TEAM_ID = 12L;
    private static final long APPLICATION_ID = 31L;

    private final SubmitTournamentApplicationOutPort applications =
            mock(SubmitTournamentApplicationOutPort.class);
    private final SubmitTournamentApplicationInPort useCase =
            new SubmitTournamentApplicationUseCase(applications);

    @Test
    void saves_the_application_for_the_coachs_team_and_returns_its_identifiers() {
        prepareCoachAndTournament();

        var result = useCase.submit(USER_ID, TOURNAMENT_ID, TEAM_ID);

        assertThat(result).isEqualTo(new TournamentApplicationResult(APPLICATION_ID, TOURNAMENT_ID, TEAM_ID));
        var order = Mockito.inOrder(applications);
        order.verify(applications).tournamentExists(TOURNAMENT_ID);
        order.verify(applications).isCoachOfTeam(USER_ID, TEAM_ID);
        order.verify(applications).saveIfAbsent(TOURNAMENT_ID, TEAM_ID);
    }

    @Test
    void rejects_an_application_for_a_missing_tournament() {
        when(applications.tournamentExists(TOURNAMENT_ID)).thenReturn(false);

        var failure = catchThrowable(() -> useCase.submit(USER_ID, TOURNAMENT_ID, TEAM_ID));

        assertThat(failure).isExactlyInstanceOf(TournamentNotFoundException.class).hasMessage("TOURNAMENT_NOT_FOUND");
        Mockito.verify(applications).tournamentExists(TOURNAMENT_ID);
        Mockito.verifyNoMoreInteractions(applications);
    }

    @Test
    void rejects_an_application_without_a_confirmed_coach_link_to_the_team() {
        when(applications.tournamentExists(TOURNAMENT_ID)).thenReturn(true);
        when(applications.isCoachOfTeam(USER_ID, TEAM_ID)).thenReturn(false);

        var failure = catchThrowable(() -> useCase.submit(USER_ID, TOURNAMENT_ID, TEAM_ID));

        assertThat(failure).isExactlyInstanceOf(TournamentApplicationForbiddenException.class)
                .hasMessage("TEAM_APPLICATION_FORBIDDEN");
        Mockito.verify(applications, Mockito.never()).saveIfAbsent(TOURNAMENT_ID, TEAM_ID);
    }

    @Test
    void returns_the_same_application_on_retry() {
        prepareCoachAndTournament();
        var first = useCase.submit(USER_ID, TOURNAMENT_ID, TEAM_ID);

        var retry = useCase.submit(USER_ID, TOURNAMENT_ID, TEAM_ID);

        assertThat(retry).isEqualTo(first);
        Mockito.verify(applications, Mockito.times(2)).saveIfAbsent(TOURNAMENT_ID, TEAM_ID);
    }

    @Test
    void rejects_a_retry_after_the_coach_loses_the_link_to_the_team() {
        prepareCoachAndTournament();
        when(applications.isCoachOfTeam(USER_ID, TEAM_ID)).thenReturn(true, false);
        useCase.submit(USER_ID, TOURNAMENT_ID, TEAM_ID);

        var failure = catchThrowable(() -> useCase.submit(USER_ID, TOURNAMENT_ID, TEAM_ID));

        assertThat(failure).isExactlyInstanceOf(TournamentApplicationForbiddenException.class);
        Mockito.verify(applications).saveIfAbsent(TOURNAMENT_ID, TEAM_ID);
    }

    private void prepareCoachAndTournament() {
        when(applications.tournamentExists(TOURNAMENT_ID)).thenReturn(true);
        when(applications.isCoachOfTeam(USER_ID, TEAM_ID)).thenReturn(true);
        when(applications.saveIfAbsent(TOURNAMENT_ID, TEAM_ID)).thenReturn(APPLICATION_ID);
    }
}
