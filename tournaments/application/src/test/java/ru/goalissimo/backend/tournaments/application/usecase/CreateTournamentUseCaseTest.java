package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentCommand;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentResult;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.CreateTournamentInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SaveTournamentOutPort;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

// Каждый сценарий проверяет результат вызова и взаимодействие с портом сохранения.
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class CreateTournamentUseCaseTest {

    private static final long USER_ID = 19L;
    private static final long ORGANIZER_ID = 42L;
    private static final long TOURNAMENT_ID = 57L;
    private static final String TITLE = "Весенний турнир";
    private static final int PLAYERS_PER_TEAM = 7;
    private static final int PLANNED_TEAM_COUNT = 16;

    private final FindOrganizerOutPort organizers = mock(FindOrganizerOutPort.class);
    private final SaveTournamentOutPort tournaments = mock(SaveTournamentOutPort.class);
    private final CreateTournamentInPort useCase = new CreateTournamentUseCase(organizers, tournaments);

    @ParameterizedTest
    @CsvSource({
        "CUP_WITH_GROUP_STAGE, 4, Турнир для любителей, 2027-04-10",
        "CHAMPIONSHIP, , , ",
        "CUP, , , "
    })
    void creates_tournament_with_the_organizer_profile_and_returns_its_id_and_parameters(
            TournamentFormat format, Integer groupCount, String description, LocalDate startDate
    ) {
        var command = new CreateTournamentCommand(TITLE, description, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, format, groupCount, startDate);
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID));
        when(tournaments.save(any(Tournament.class))).thenReturn(TOURNAMENT_ID);

        var result = useCase.create(USER_ID, command);

        var saved = ArgumentCaptor.forClass(Tournament.class);
        verify(tournaments).save(saved.capture());
        assertThat(saved.getValue()).extracting(Tournament::getOrganizerId, Tournament::getTitle,
                Tournament::getDescription, Tournament::getPlayersPerTeam, Tournament::getPlannedTeamCount,
                Tournament::getFormat, Tournament::getGroupCount, Tournament::getStartDate)
                .containsExactly(ORGANIZER_ID, TITLE, description, PLAYERS_PER_TEAM, PLANNED_TEAM_COUNT,
                        format, groupCount, startDate);
        assertThat(result).isEqualTo(new CreateTournamentResult(TOURNAMENT_ID, saved.getValue()));
    }

    @Test
    void rejects_creation_if_the_user_has_no_organizer_profile() {
        var command = new CreateTournamentCommand(TITLE, null, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, TournamentFormat.CUP, null, null);
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.empty());

        var failure = catchThrowable(() -> useCase.create(USER_ID, command));

        assertThat(failure).isExactlyInstanceOf(OrganizerProfileNotFoundException.class)
                .hasMessage("ORGANIZER_PROFILE_NOT_FOUND");
        verifyNoInteractions(tournaments);
    }

    @ParameterizedTest
    @CsvSource({
        "CUP_WITH_GROUP_STAGE, 16, INVALID_GROUP_COUNT",
        "CUP, , INVALID_PLANNED_TEAM_COUNT"
    })
    void rejects_invalid_tournament_parameters_without_saving(
            TournamentFormat format, Integer plannedTeamCount, String message
    ) {
        var command = new CreateTournamentCommand(TITLE, null, PLAYERS_PER_TEAM,
                plannedTeamCount, format, null, null);
        when(organizers.findIdByUserId(USER_ID)).thenReturn(Optional.of(ORGANIZER_ID));

        var failure = catchThrowable(() -> useCase.create(USER_ID, command));

        assertThat(failure).isExactlyInstanceOf(IllegalArgumentException.class).hasMessage(message);
        verifyNoInteractions(tournaments);
    }
}
