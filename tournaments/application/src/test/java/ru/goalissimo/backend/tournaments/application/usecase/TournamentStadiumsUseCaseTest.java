package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentStadiumCommand;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;
import ru.goalissimo.backend.tournaments.application.exception.StadiumAccessException;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentStadiumsOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentStadiumsUseCaseTest {

    private static final long OWNER = 10;
    private static final long TOURNAMENT = 8;
    private static final long STADIUM = 4;
    private static final StadiumDetails DETAILS = new StadiumDetails("Арена", "Казань", "Поле, 1", 200);
    private static final Instant START = Instant.parse("2030-05-01T09:00:00Z");
    private static final StadiumWindow WINDOW = new StadiumWindow(START, START.plusSeconds(3600));
    private static final TournamentStadium SAVED = new TournamentStadium(STADIUM, DETAILS, List.of(WINDOW));

    private final FindOrganizerOutPort organizers = mock(FindOrganizerOutPort.class);
    private final TournamentTeamsOutPort tournaments = mock(TournamentTeamsOutPort.class);
    private final TournamentStadiumsOutPort stadiums = mock(TournamentStadiumsOutPort.class);
    private final TournamentScheduleOutPort matches = mock(TournamentScheduleOutPort.class);
    private final TournamentStadiumsUseCase useCase =
            new TournamentStadiumsUseCase(organizers, tournaments, stadiums, matches);

    @BeforeEach
    void set_up_tournament() {
        var cup = new Tournament(2, "Турнир", null, 7, 8, TournamentFormat.CUP, null, null);
        when(organizers.findIdByUserId(OWNER)).thenReturn(Optional.of(2L));
        when(tournaments.findTournamentForUpdate(TOURNAMENT)).thenReturn(Optional.of(cup));
        when(tournaments.findTournament(TOURNAMENT)).thenReturn(Optional.of(cup));
    }

    @Test
    void attaches_the_stadium_before_saving_its_first_windows() {
        var command = new CreateTournamentStadiumCommand(DETAILS, List.of(WINDOW));
        when(stadiums.attach(TOURNAMENT, 2, DETAILS)).thenReturn(STADIUM);
        when(stadiums.find(TOURNAMENT, STADIUM)).thenReturn(Optional.of(SAVED));

        var result = useCase.create(OWNER, TOURNAMENT, command);

        var order = inOrder(tournaments, stadiums);
        order.verify(tournaments).findTournamentForUpdate(TOURNAMENT);
        order.verify(stadiums).attach(TOURNAMENT, 2, DETAILS);
        order.verify(stadiums).append(TOURNAMENT, STADIUM, List.of(WINDOW));
        assertThat(result).isSameAs(SAVED);
    }

    @Test
    void refuses_to_add_a_window_to_a_foreign_tournament() {
        when(organizers.findIdByUserId(18)).thenReturn(Optional.of(3L));

        assertThatThrownBy(() -> useCase.addWindow(18, TOURNAMENT, STADIUM, WINDOW))
                .isInstanceOf(TournamentOrganizerMismatchException.class);
        verifyNoInteractions(stadiums);
    }

    @Test
    void checks_ownership_before_changing_a_window() {
        when(organizers.findIdByUserId(18)).thenReturn(Optional.of(3L));

        assertThatThrownBy(() -> useCase.changeWindow(18, TOURNAMENT, STADIUM, WINDOW, null))
                .isInstanceOf(TournamentOrganizerMismatchException.class);
        verifyNoInteractions(stadiums);
    }

    @Test
    void refuses_to_replace_an_unknown_window() {
        assertThatThrownBy(() -> useCase.changeWindow(OWNER, TOURNAMENT, STADIUM, WINDOW, WINDOW))
                .isInstanceOf(StadiumAccessException.class).hasMessage("STADIUM_WINDOW_NOT_FOUND");
    }

    @Test
    void rejects_a_stadium_outside_the_tournament() {
        assertThatThrownBy(() -> useCase.addWindow(OWNER, TOURNAMENT, STADIUM, WINDOW))
                .isInstanceOf(StadiumAccessException.class).hasMessage("STADIUM_NOT_LINKED");
    }

    @Test
    void a_tournament_organizer_cannot_rename_a_shared_stadium_owned_by_someone_else() {
        when(stadiums.isAttached(TOURNAMENT, STADIUM)).thenReturn(true);

        assertThatThrownBy(() -> useCase.update(OWNER, TOURNAMENT, STADIUM, DETAILS))
                .isInstanceOf(StadiumAccessException.class).hasMessage("STADIUM_OWNER_REQUIRED");
    }

    @Test
    void publishes_the_linked_stadiums_and_their_windows_to_scheduling() {
        when(stadiums.findAll(TOURNAMENT)).thenReturn(List.of(SAVED));

        var result = useCase.findForScheduling(TOURNAMENT);

        assertThat(result).containsExactly(SAVED);
    }
}
