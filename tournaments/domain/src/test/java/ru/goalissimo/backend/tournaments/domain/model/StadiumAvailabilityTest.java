package ru.goalissimo.backend.tournaments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.goalissimo.backend.tournaments.domain.exception.InvalidStadiumException;

class StadiumAvailabilityTest {

    private static final Instant START = Instant.parse("2030-05-01T08:00:00Z");

    @Test
    void trims_the_stadium_name_city_and_address() {
        var details = new StadiumDetails(" Арена ", " Казань ", " ул. Поле, 1 ", 100);

        assertThat(details).usingRecursiveComparison()
                .isEqualTo(new StadiumDetails("Арена", "Казань", "ул. Поле, 1", 100));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, 500})
    void accepts_optional_nonnegative_capacity(Integer capacity) {
        var details = new StadiumDetails("Арена", "Казань", "Поле", capacity);

        assertThat(details.getCapacity()).isEqualTo(capacity);
    }

    @ParameterizedTest
    @CsvSource(value = {
        "' ',Казань,Поле,0,INVALID_STADIUM_TITLE",
        "Арена,' ',Поле,0,INVALID_STADIUM_CITY",
        "Арена,Казань,,0,INVALID_STADIUM_ADDRESS",
        "Арена,Казань,Поле,-1,INVALID_STADIUM_CAPACITY"
    })
    void rejects_invalid_stadium_details(String title, String city, String address, int capacity, String error) {
        assertThatThrownBy(() -> new StadiumDetails(title, city, address, capacity))
                .isInstanceOf(InvalidStadiumException.class).hasMessage(error);
    }

    @Test
    void loses_coverage_only_when_no_single_remaining_window_contains_the_whole_match() {
        var end = START.plusSeconds(3600);
        var match = new MatchPlacement(new MatchPair(1, 2), 3, START, end);
        var exact = new StadiumWindow(START, end);
        var wider = new StadiumWindow(START.minusSeconds(1), end.plusSeconds(1));
        var first = new StadiumWindow(START, START.plusSeconds(1800));
        var second = new StadiumWindow(first.getEnd(), end);

        var losesLast = match.losesCoverage(exact, List.of(first, second));
        var keepsOther = match.losesCoverage(wider, List.of(exact));
        var wasOutside = match.losesCoverage(first, List.of());

        assertThat(List.of(losesLast, keepsOther, wasOutside)).containsExactly(true, false, false);
    }

    @Test
    void preserves_the_shared_boundary_of_adjacent_windows_as_an_instant() {
        var end = OffsetDateTime.parse("2030-05-01T12:00:00+03:00").toInstant();
        var nextStart = OffsetDateTime.parse("2030-05-01T10:00:00+01:00").toInstant();

        var first = new StadiumWindow(START, end);
        var second = new StadiumWindow(nextStart, end.plusSeconds(3600));

        assertThat(first.getEnd()).isEqualTo(second.getStart());
    }

    @ParameterizedTest
    @ValueSource(longs = {-1L, 0L, 1L})
    void rejects_windows_without_positive_duration_at_database_precision(long durationNanos) {
        var end = START.plusNanos(durationNanos);

        assertThatThrownBy(() -> new StadiumWindow(START, end))
                .isInstanceOf(InvalidStadiumException.class).hasMessage("INVALID_STADIUM_WINDOW");
    }
}
