package ru.goalissimo.backend.matches.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.exception.MatchRefereeException;
import ru.goalissimo.backend.matches.application.port.out.MatchRefereeOutPort;

class AssignMatchRefereeUseCaseTest {

    private static final long MATCH = 7;
    private static final int REFEREE = 31;
    private static final MatchEditor OWNER = new MatchEditor(13, true, false);
    private final MatchRefereeOutPort store = mock(MatchRefereeOutPort.class);
    private final AssignMatchRefereeUseCase useCase = new AssignMatchRefereeUseCase(store);

    @BeforeEach
    void runTransaction() {
        doAnswer(call -> {
            call.getArgument(0, Runnable.class).run();
            return null;
        }).when(store).inWriteTransaction(ArgumentMatchers.any());
    }

    @Test
    void assignsEligibleRefereeForOwner() {
        when(store.lockMatchOwner(MATCH)).thenReturn(Optional.of(OWNER.getUserId()));
        when(store.findRefereeRole(REFEREE)).thenReturn(Optional.of(true));

        useCase.assign(MATCH, OWNER, REFEREE);

        verify(store).assign(MATCH, REFEREE);
    }

    @Test
    void requiresOrganizerRoleEvenForOwner() {
        var editor = new MatchEditor(OWNER.getUserId(), false, true);

        var error = catchThrowableOfType(MatchRefereeException.class, () -> useCase.assign(MATCH, editor, REFEREE));

        assertThat(error).hasMessage("MATCH_REFEREE_FORBIDDEN");
    }

    @Test
    void rejectsMissingMatch() {
        when(store.lockMatchOwner(MATCH)).thenReturn(Optional.empty());

        var error = catchThrowableOfType(MatchRefereeException.class, () -> useCase.assign(MATCH, OWNER, REFEREE));

        assertThat(error).hasMessage("MATCH_NOT_FOUND");
    }

    @Test
    void rejectsForeignTournament() {
        when(store.lockMatchOwner(MATCH)).thenReturn(Optional.of(99L));

        var error = catchThrowableOfType(MatchRefereeException.class, () -> useCase.assign(MATCH, OWNER, REFEREE));

        assertThat(error).hasMessage("MATCH_REFEREE_FORBIDDEN");
    }

    @Test
    void rejectsMissingProfile() {
        when(store.lockMatchOwner(MATCH)).thenReturn(Optional.of(OWNER.getUserId()));

        var error = catchThrowableOfType(MatchRefereeException.class, () -> useCase.assign(MATCH, OWNER, REFEREE));

        assertThat(error).hasMessage("REFEREE_NOT_FOUND");
    }

    @Test
    void rejectsProfileWithoutRole() {
        when(store.lockMatchOwner(MATCH)).thenReturn(Optional.of(OWNER.getUserId()));
        when(store.findRefereeRole(REFEREE)).thenReturn(Optional.of(false));

        var error = catchThrowableOfType(MatchRefereeException.class, () -> useCase.assign(MATCH, OWNER, REFEREE));

        assertThat(error).hasMessage("REFEREE_ROLE_REQUIRED");
    }
}
