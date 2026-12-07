package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.tournaments.application.dto.CreateTeamCommand;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;
import ru.goalissimo.backend.tournaments.application.port.out.TeamSetupOutPort;

class TeamSetupUseCaseTest {

    private final TeamSetupOutPort teams = mock(TeamSetupOutPort.class);
    private final TeamSetupUseCase setup = new TeamSetupUseCase(
            userId -> userId == 10 ? Optional.of(1L) : Optional.empty(), teams);

    @Test
    void creates_a_team_for_an_organizer() {
        var command = new CreateTeamCommand("Север", "Описание", null);
        var saved = new TeamDetails(5, "Север", "Описание", null);
        when(teams.create(command)).thenReturn(saved);

        var result = setup.create(10, command);

        assertThat(result).isEqualTo(saved);
    }

    @Test
    void a_user_without_organizer_profile_cannot_create_a_team() {
        var command = new CreateTeamCommand("Север", null, null);

        assertThatThrownBy(() -> setup.create(2, command)).isInstanceOf(OrganizerProfileNotFoundException.class);
    }

    @Test
    void a_user_without_organizer_profile_cannot_confirm_a_coach() {
        assertThatThrownBy(() -> setup.confirmCoach(2, 5, 8)).isInstanceOf(OrganizerProfileNotFoundException.class);
    }

    @Test
    void confirms_a_coach_profile_for_an_existing_team() {
        when(teams.teamExists(5)).thenReturn(true);
        when(teams.findCoachId(8)).thenReturn(Optional.of(9L));

        setup.confirmCoach(10, 5, 8);

        verify(teams).confirmCoach(5, 9);
    }

    @Test
    void rejects_a_missing_team() {
        assertThatThrownBy(() -> setup.confirmCoach(10, 1, 8))
                .isInstanceOf(TeamManagementException.class).hasMessage("TEAM_NOT_FOUND");
    }

    @Test
    void rejects_a_missing_coach() {
        when(teams.teamExists(5)).thenReturn(true);

        assertThatThrownBy(() -> setup.confirmCoach(10, 5, 8))
                .isInstanceOf(TeamManagementException.class).hasMessage("COACH_NOT_FOUND");
    }
}
