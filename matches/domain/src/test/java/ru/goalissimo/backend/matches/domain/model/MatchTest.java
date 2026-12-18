package ru.goalissimo.backend.matches.domain.model;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MatchTest {

    private static final Instant START = Instant.parse("2030-08-10T08:00:00Z");

    @Test
    void rejects_the_same_team_on_both_sides() {
        assertThatThrownBy(() -> new Match(1, 2, 3, 3, 4, null, START, START.plusSeconds(3600)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("MATCH_TEAMS_MUST_DIFFER");
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejects_end_time_at_or_before_kickoff(long duration) {
        assertThatThrownBy(() -> new Match(1, 2, 3, 4, 5, null, START, START.plusSeconds(duration)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("INVALID_MATCH_TIME");
    }
}
