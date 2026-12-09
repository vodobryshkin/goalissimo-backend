package ru.goalissimo.backend.tournaments.domain.model;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Getter;
import ru.goalissimo.backend.tournaments.domain.exception.InvalidStadiumException;

/**
 * Полуоткрытый период доступности стадиона с исключённой правой границей.
 */
@Getter
public final class StadiumWindow {

    private static final String INVALID_WINDOW = "INVALID_STADIUM_WINDOW";

    private final Instant start;
    private final Instant end;

    /**
     * Создаёт период в абсолютном времени с точностью до микросекунд PostgreSQL.
     *
     * @param start включённая граница
     * @param end исключённая граница
     * @throws InvalidStadiumException если границы отсутствуют или период пуст либо отрицателен
     */
    public StadiumWindow(Instant start, Instant end) {
        if (start == null || end == null) {
            throw new InvalidStadiumException(INVALID_WINDOW);
        }
        this.start = start.truncatedTo(ChronoUnit.MICROS);
        this.end = end.truncatedTo(ChronoUnit.MICROS);
        if (!this.start.isBefore(this.end)) {
            throw new InvalidStadiumException(INVALID_WINDOW);
        }
    }
}
