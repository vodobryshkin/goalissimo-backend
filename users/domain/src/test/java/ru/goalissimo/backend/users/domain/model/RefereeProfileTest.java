package ru.goalissimo.backend.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RefereeProfileTest {

    @Test
    void accepts_unknown_start_date() {
        var profile = new RefereeProfile("REGIONAL", null);

        assertThat(profile.getRefereeSince()).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void rejects_missing_qualification(String qualification) {
        assertThatThrownBy(() -> new RefereeProfile(qualification, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("REFEREE_QUALIFICATION_REQUIRED");
    }
}
