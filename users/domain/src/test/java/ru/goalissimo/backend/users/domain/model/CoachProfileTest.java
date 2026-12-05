package ru.goalissimo.backend.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CoachProfileTest {

    @Test
    void accepts_missing_start_date() {
        var profile = new CoachProfile(1L, "UEFA_C", null);

        assertThat(profile.getCoachesSince()).isNull();
    }

    @Test
    void rejects_nonpositive_team_id() {
        assertThatThrownBy(() -> new CoachProfile(0L, "UEFA_C", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("INVALID_TEAM_ID");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void rejects_missing_qualification(String qualification) {
        assertThatThrownBy(() -> new CoachProfile(1L, qualification, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("COACH_QUALIFICATION_REQUIRED");
    }
}
