package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.dto.TeamPlayer;
import ru.goalissimo.backend.tournaments.application.dto.TeamRosterResult;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;
import ru.goalissimo.backend.tournaments.application.port.out.TeamRosterOutPort;

class TeamRosterUseCaseTest {

    private static final TeamDetails TEAM = new TeamDetails(7, "Север", "Описание", null);
    private static final TeamPlayer PLAYER = new TeamPlayer(12, "Футболист");

    private final TeamRosterOutPort teams = mock(TeamRosterOutPort.class);
    private final TeamRosterUseCase roster = new TeamRosterUseCase(teams);

    @Test
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    void reads_team_details_and_players_for_its_coach() {
        when(teams.findTeam(7, false)).thenReturn(Optional.of(TEAM));
        when(teams.isConfirmedCoach(7, 10)).thenReturn(true);
        when(teams.findPlayers(7, true)).thenReturn(List.of(PLAYER));

        var result = roster.get(10, 7);

        assertThat(result).isEqualTo(new TeamRosterResult(TEAM, List.of(PLAYER), List.of()));
        verify(teams, never()).findTeam(7, true);
    }

    @Test
    void requires_a_confirmed_link_before_reading_the_roster() {
        when(teams.findTeam(7, false)).thenReturn(Optional.of(TEAM));

        assertThatThrownBy(() -> roster.get(10, 7))
                .isInstanceOf(TeamManagementException.class).hasMessage("TEAM_COACH_REQUIRED");
    }

    @Test
    void rejects_adding_an_unknown_player() {
        when(teams.findTeam(7, true)).thenReturn(Optional.of(TEAM));
        when(teams.isConfirmedCoach(7, 10)).thenReturn(true);

        assertThatThrownBy(() -> roster.add(10, 7, 12))
                .isInstanceOf(TeamManagementException.class).hasMessage("PLAYER_NOT_FOUND");
    }

    @Test
    void removes_the_player_from_the_selected_team() {
        when(teams.findTeam(7, true)).thenReturn(Optional.of(TEAM));
        when(teams.isConfirmedCoach(7, 10)).thenReturn(true);

        roster.remove(10, 7, 12);

        verify(teams).removePlayer(7, 12);
    }
}
