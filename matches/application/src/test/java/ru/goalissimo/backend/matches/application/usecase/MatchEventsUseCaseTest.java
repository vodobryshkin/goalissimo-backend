package ru.goalissimo.backend.matches.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.dto.MatchEventChanges;
import ru.goalissimo.backend.matches.application.exception.MatchEventEditException;
import ru.goalissimo.backend.matches.application.port.out.MatchEventsOutPort;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;
import ru.goalissimo.backend.matches.domain.model.MatchEventType;

class MatchEventsUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final long MATCH_ID = 1L;
    private static final long EVENT_ID = 2L;
    private static final long PLAYER_ID = 3L;
    private static final String DESCRIPTION = "Событие матча";
    private static final MatchEditor EDITOR = new MatchEditor(4L, true, false);
    private static final MatchEventChanges CHANGE_TYPE = new MatchEventChanges(null, false, MatchEventType.GOAL, null);

    private final MatchEventsOutPort events = mock(MatchEventsOutPort.class);
    private final MatchEventsUseCase useCase = new MatchEventsUseCase(events, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void given_an_existing_event() {
        when(events.inWriteTransaction(any())).thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(0).get());
        when(events.lockMatchStart(MATCH_ID)).thenReturn(Optional.of(NOW));
        when(events.canEdit(MATCH_ID, EDITOR)).thenReturn(true);
        when(events.findById(MATCH_ID, EVENT_ID)).thenReturn(Optional.of(
                new MatchEvent(EVENT_ID, MATCH_ID, PLAYER_ID, MatchEventType.YELLOW_CARD, DESCRIPTION)));
    }

    @Test
    void preserves_the_existing_roster_player_when_changing_the_type_to_goal() {
        var goal = new MatchEvent(EVENT_ID, MATCH_ID, PLAYER_ID, MatchEventType.GOAL, DESCRIPTION);
        when(events.isRosterPlayer(MATCH_ID, PLAYER_ID)).thenReturn(true);
        when(events.update(goal)).thenReturn(goal);

        var result = useCase.update(MATCH_ID, EVENT_ID, EDITOR, CHANGE_TYPE);

        assertThat(result).isEqualTo(goal);
    }

    @Test
    void rejects_an_existing_player_outside_the_roster_when_changing_the_type_to_goal() {
        when(events.isRosterPlayer(MATCH_ID, PLAYER_ID)).thenReturn(false);

        assertThatThrownBy(() -> useCase.update(MATCH_ID, EVENT_ID, EDITOR, CHANGE_TYPE))
                .isInstanceOf(MatchEventEditException.class).hasMessage("PLAYER_NOT_IN_MATCH_ROSTER");
    }
}
