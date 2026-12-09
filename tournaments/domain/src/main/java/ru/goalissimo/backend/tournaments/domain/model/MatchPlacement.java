package ru.goalissimo.backend.tournaments.domain.model;

import java.time.Instant;
import lombok.Getter;

/**
 * Матч с назначенной площадкой и полуоткрытым интервалом времени.
 */
@Getter
public final class MatchPlacement {

    private final MatchPair pair;
    private final long stadiumId;
    private final Instant start;
    private final Instant end;

    /**
     * Создаёт размещение матча.
     *
     * @param pair соперники
     * @param stadiumId идентификатор стадиона
     * @param start включённая граница времени
     * @param end исключённая граница времени
     */
    public MatchPlacement(MatchPair pair, long stadiumId, Instant start, Instant end) {
        this.pair = pair;
        this.stadiumId = stadiumId;
        this.start = start;
        this.end = end;
    }
}
