package ru.goalissimo.backend.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PlayerProfileTest {

    @Test
    void accepts_missing_measurements() {
        var profile = new PlayerProfile(null, null, null);

        assertThat(profile.getHeightMeters()).isNull();
    }

    @Test
    void rejects_zero_height() {
        assertThatThrownBy(() -> new PlayerProfile(BigDecimal.ZERO, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("INVALID_PLAYER_HEIGHT");
    }

    @Test
    void rejects_negative_weight() {
        var weight = BigDecimal.valueOf(-1);
        assertThatThrownBy(() -> new PlayerProfile(null, weight, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("INVALID_PLAYER_WEIGHT");
    }
}
