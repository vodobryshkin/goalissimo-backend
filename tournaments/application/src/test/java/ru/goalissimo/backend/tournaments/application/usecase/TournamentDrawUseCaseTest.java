package ru.goalissimo.backend.tournaments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGeneratorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.tournaments.application.dto.DrawPhase;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentDrawOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;
import ru.goalissimo.backend.tournaments.domain.service.DrawAlgorithm;

@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class TournamentDrawUseCaseTest {

    private static final long OWNER = 10;
    private static final long TOURNAMENT = 8;
    private static final long DRAW_ID = 19;
    private static final long REVISION = 4;
    private static final List<List<Long>> POTS = List.of(List.of(1L, 2L), List.of(3L, 4L));
    private static final DrawLayout LAYOUT = new DrawLayout(
            TournamentFormat.CUP_WITH_GROUP_STAGE, List.of(), List.of(), List.of(List.of(1L, 3L), List.of(2L, 4L)));

    private final FindOrganizerOutPort organizers = mock(FindOrganizerOutPort.class);
    private final TournamentTeamsOutPort teams = mock(TournamentTeamsOutPort.class);
    private final TournamentDrawOutPort draws = mock(TournamentDrawOutPort.class);
    private final TournamentDrawUseCase useCase = new TournamentDrawUseCase(
            organizers, teams, draws, new DrawAlgorithm(RandomGeneratorFactory.getDefault().create(37L)));

    @BeforeEach
    void set_up_tournament() {
        var tournament = new Tournament(2, "Кубок", null, 7, 4, TournamentFormat.CUP_WITH_GROUP_STAGE, 2, null);
        when(organizers.findIdByUserId(OWNER)).thenReturn(Optional.of(2L));
        when(teams.findTournamentForUpdate(TOURNAMENT)).thenReturn(Optional.of(tournament));
        when(teams.findTournament(TOURNAMENT)).thenReturn(Optional.of(tournament));
        when(teams.findParticipants(TOURNAMENT)).thenReturn(List.of(
                new TournamentTeam(1, "А"), new TournamentTeam(2, "Б"),
                new TournamentTeam(3, "В"), new TournamentTeam(4, "Г")));
    }

    @Test
    void previews_pots_separately_and_requires_their_confirmation() {
        when(draws.rosterRevision(TOURNAMENT)).thenReturn(REVISION);
        when(draws.replace(TOURNAMENT, REVISION, DrawPhase.POTS_READY, POTS, null)).thenReturn(DRAW_ID);

        var prepared = useCase.start(OWNER, TOURNAMENT, Map.of(1L, 40, 2L, 30, 3L, 20, 4L, 10));
        when(draws.find(TOURNAMENT)).thenReturn(Optional.of(prepared));

        assertThat(prepared.getPots()).isEqualTo(POTS);
        assertThat(prepared.getLayout()).isNull();
        assertThatThrownBy(() -> useCase.confirm(OWNER, TOURNAMENT, DRAW_ID))
                .isInstanceOf(DrawStateException.class).hasMessage("DRAW_POTS_CONFIRMATION_REQUIRED");
    }

    @Test
    void confirming_pots_produces_the_draft() {
        when(draws.rosterRevision(TOURNAMENT)).thenReturn(REVISION);
        when(draws.find(TOURNAMENT)).thenReturn(Optional.of(snapshot(DrawPhase.POTS_READY, null)));

        var draft = useCase.confirmPots(OWNER, TOURNAMENT, DRAW_ID);

        assertThat(draft.getPhase()).isEqualTo(DrawPhase.DRAFT);
        assertThat(draft.getLayout().getGroups()).hasSize(2);
    }

    @Test
    void refuses_to_confirm_after_a_roster_edit_even_when_the_team_ids_are_the_same() {
        when(draws.find(TOURNAMENT)).thenReturn(Optional.of(snapshot(DrawPhase.DRAFT, LAYOUT)));
        when(draws.rosterRevision(TOURNAMENT)).thenReturn(REVISION + 1);

        assertThatThrownBy(() -> useCase.confirm(OWNER, TOURNAMENT, DRAW_ID))
                .isInstanceOf(DrawStateException.class).hasMessage("DRAW_STALE");
    }

    @Test
    void excludes_drafts_from_schedule_and_returns_only_a_confirmed_result() {
        var draft = snapshot(DrawPhase.DRAFT, LAYOUT);
        when(draws.find(TOURNAMENT)).thenReturn(Optional.of(draft));
        when(draws.rosterRevision(TOURNAMENT)).thenReturn(REVISION);

        var awaitingConfirmation = useCase.findConfirmed(TOURNAMENT);
        var confirmed = useCase.confirm(OWNER, TOURNAMENT, DRAW_ID);
        when(draws.find(TOURNAMENT)).thenReturn(Optional.of(confirmed));
        var retry = useCase.confirm(OWNER, TOURNAMENT, DRAW_ID);

        assertThat(awaitingConfirmation).isEmpty();
        assertThat(retry).isSameAs(confirmed);
        assertThat(useCase.findConfirmed(TOURNAMENT)).contains(confirmed);
    }

    @Test
    void rejects_a_foreign_organizer_before_reading_draw_state() {
        when(organizers.findIdByUserId(20)).thenReturn(Optional.of(3L));

        assertThatThrownBy(() -> useCase.start(20, TOURNAMENT, Map.of()))
                .isInstanceOf(TournamentOrganizerMismatchException.class);
        verifyNoInteractions(draws);
    }

    @Test
    void redraw_replaces_the_draft_id_and_refuses_the_old_confirmation() {
        var first = snapshot(DrawPhase.DRAFT, LAYOUT);
        var ratings = Map.of(1L, 40, 2L, 30, 3L, 20, 4L, 10);
        when(draws.rosterRevision(TOURNAMENT)).thenReturn(REVISION);
        when(draws.find(TOURNAMENT)).thenReturn(Optional.of(first));
        when(draws.replace(TOURNAMENT, REVISION, DrawPhase.POTS_READY, POTS, null)).thenReturn(20L);

        var replacement = useCase.redraw(OWNER, TOURNAMENT, DRAW_ID, ratings);
        when(draws.find(TOURNAMENT)).thenReturn(Optional.of(replacement));

        assertThat(replacement.getId()).isEqualTo(20L);
        assertThat(replacement.getPhase()).isEqualTo(DrawPhase.POTS_READY);
        assertThatThrownBy(() -> useCase.confirm(OWNER, TOURNAMENT, DRAW_ID))
                .isInstanceOf(DrawStateException.class).hasMessage("DRAW_STALE");
    }

    @Test
    void redraw_refuses_to_overwrite_confirmed_result() {
        var confirmed = snapshot(DrawPhase.CONFIRMED, LAYOUT);
        when(draws.find(TOURNAMENT)).thenReturn(Optional.of(confirmed));
        when(draws.rosterRevision(TOURNAMENT)).thenReturn(REVISION);

        assertThatThrownBy(() -> useCase.redraw(OWNER, TOURNAMENT, DRAW_ID, Map.of()))
                .isInstanceOf(DrawStateException.class).hasMessage("DRAW_ALREADY_CONFIRMED");
        assertThat(useCase.findConfirmed(TOURNAMENT)).contains(confirmed);
        verify(draws, org.mockito.Mockito.never()).update(confirmed);
    }

    private static DrawSnapshot snapshot(DrawPhase phase, DrawLayout layout) {
        return new DrawSnapshot(DRAW_ID, TOURNAMENT, REVISION, phase, POTS, layout);
    }
}
