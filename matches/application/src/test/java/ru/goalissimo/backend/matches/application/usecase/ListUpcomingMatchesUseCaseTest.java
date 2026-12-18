package ru.goalissimo.backend.matches.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.goalissimo.backend.matches.application.dto.UpcomingMatchPage;
import ru.goalissimo.backend.matches.application.port.out.FindUpcomingMatchesOutPort;

class ListUpcomingMatchesUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private final FindUpcomingMatchesOutPort matches = mock(FindUpcomingMatchesOutPort.class);
    private final ListUpcomingMatchesUseCase useCase =
            new ListUpcomingMatchesUseCase(matches, Clock.fixed(NOW, ZoneOffset.UTC));

    @ParameterizedTest
    @CsvSource(value = {"'  Политех  Юниоры  '|'Политех  Юниоры'", "'   '|''"}, delimiter = '|')
    void uses_current_time_normalizes_search_and_passes_pagination_through(
            String query, String normalized
    ) {
        var empty = new UpcomingMatchPage(List.of(), 2, 5, 0, 0);
        when(matches.findStartingFrom(NOW, normalized, 2, 5)).thenReturn(empty);

        assertThat(useCase.list(query, 2, 5)).isEqualTo(empty);
    }
}
