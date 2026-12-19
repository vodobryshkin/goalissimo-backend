package ru.goalissimo.backend.tournaments.domain.model;

import java.time.Instant;
import java.util.List;
import lombok.Getter;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException.Reason;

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

    /**
     * Проверяет пересечение двух полуоткрытых интервалов.
     *
     * @param otherStart начало другого интервала
     * @param otherEnd окончание другого интервала
     * @return true, если интервалы имеют общее время
     */
    public boolean overlaps(Instant otherStart, Instant otherEnd) {
        return start.isBefore(otherEnd) && end.isAfter(otherStart);
    }

    /**
     * Проверяет, лишает ли изменение доступности матч последнего подходящего окна.
     *
     * @param original изменяемое окно стадиона
     * @param remaining все окна этого стадиона после операции
     * @return true, если исходное окно вмещало матч, а теперь ни одно окно его не вмещает
     */
    public boolean losesCoverage(StadiumWindow original, List<StadiumWindow> remaining) {
        return fits(original) && remaining.stream().noneMatch(this::fits);
    }

    /**
     * Проверяет окно стадиона и пересечения с другими матчами.
     *
     * @param windows окна этой площадки в турнире
     * @param bookings остальные временные размещения
     * @throws ScheduleRulesException если окно не вмещает матч или ресурс занят
     */
    public void checkAvailability(List<StadiumWindow> windows, List<MatchPlacement> bookings) {
        if (windows.stream().noneMatch(this::fits)) {
            throw new ScheduleRulesException(Reason.SCHEDULE_OUTSIDE_STADIUM_WINDOW);
        }
        for (MatchPlacement booking : bookings) {
            if (booking.overlaps(start, end)) {
                checkBooking(booking);
            }
        }
    }

    private boolean fits(StadiumWindow window) {
        return !start.isBefore(window.getStart()) && !end.isAfter(window.getEnd());
    }

    private void checkBooking(MatchPlacement booking) {
        if (stadiumId == booking.stadiumId) {
            throw new ScheduleRulesException(Reason.SCHEDULE_STADIUM_BUSY);
        }
        if (pair.sharesTeam(booking.pair)) {
            throw new ScheduleRulesException(Reason.SCHEDULE_TEAM_BUSY);
        }
    }
}
