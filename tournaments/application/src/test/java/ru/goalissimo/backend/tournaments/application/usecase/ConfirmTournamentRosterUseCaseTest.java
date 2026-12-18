package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.dto.TeamPlayer;
import ru.goalissimo.backend.tournaments.application.dto.TournamentRosterResult;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;
import ru.goalissimo.backend.tournaments.application.port.out.TeamRosterOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentRosterOutPort;

class ConfirmTournamentRosterUseCaseTest {

    private final TeamRosterOutPort teams = mock(TeamRosterOutPort.class);
    private final TournamentRosterOutPort confirmations = mock(TournamentRosterOutPort.class);
    private final ConfirmTournamentRosterUseCase useCase = new ConfirmTournamentRosterUseCase(teams, confirmations);

    @BeforeEach
    void allow_the_coach() {
        when(teams.findTeam(7, true)).thenReturn(Optional.of(new TeamDetails(7, "Север", null, null)));
        when(teams.isConfirmedCoach(7, 10)).thenReturn(true);
    }

    @Test
    void confirms_the_current_players_when_they_are_enough() {
        when(confirmations.playersPerTeam(6, 7)).thenReturn(Optional.of(2));
        when(teams.findPlayers(7, true)).thenReturn(List.of(new TeamPlayer(3, "Первый"), new TeamPlayer(4, "Второй")));
        when(confirmations.save(6, 7)).thenReturn(List.of(3L, 4L));

        var result = useCase.confirm(10, 6, 7);

        assertThat(result).isEqualTo(new TournamentRosterResult(6, 7, List.of(3L, 4L)));
    }

    @Test
    void returns_the_snapshot_even_if_the_current_team_no_longer_has_enough_players() {
        when(confirmations.playersPerTeam(6, 7)).thenReturn(Optional.of(2));
        when(confirmations.confirmedPlayers(6, 7)).thenReturn(List.of(3L, 4L));

        var result = useCase.confirm(10, 6, 7);

        assertThat(result.getPlayerIds()).containsExactly(3L, 4L);
    }

    @Test
    void rejects_a_team_outside_the_tournament() {
        assertThatThrownBy(() -> useCase.confirm(10, 6, 7))
                .isInstanceOf(TeamManagementException.class).hasMessage("TOURNAMENT_TEAM_NOT_PARTICIPATING");
    }

    @Test
    void rejects_a_roster_with_too_few_players() {
        when(confirmations.playersPerTeam(6, 7)).thenReturn(Optional.of(2));
        when(teams.findPlayers(7, true)).thenReturn(List.of(new TeamPlayer(3, "Первый")));

        assertThatThrownBy(() -> useCase.confirm(10, 6, 7))
                .isInstanceOf(TeamManagementException.class).hasMessage("TEAM_ROSTER_TOO_SMALL");
    }
}
