package ru.goalissimo.backend.tournaments.domain.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException.Reason;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;
import ru.goalissimo.backend.tournaments.domain.model.MatchPair;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.domain.model.ScheduleVenue;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

/**
 * Формирует пары из жеребьёвки и ищет размещение матчей в доступных окнах.
 */
public final class SchedulePlanner {

    private static final int DEFAULT_SEARCH_BUDGET = 250_000;

    private final int searchBudget;

    /**
     * Создаёт планировщик со стандартным бюджетом перебора.
     */
    public SchedulePlanner() {
        this(DEFAULT_SEARCH_BUDGET);
    }

    /**
     * Создаёт планировщик с заданным бюджетом перебора.
     *
     * @param searchBudget максимальное число проверок окон и занятых интервалов
     */
    public SchedulePlanner(int searchBudget) {
        this.searchBudget = searchBudget;
    }

    /**
     * Возвращает пары чемпионата, групп или известные пары текущего раунда кубка.
     *
     * @param layout подтверждённая жеребьёвка
     * @return пары соперников в порядке жеребьёвки
     */
    public static List<MatchPair> fixtures(DrawLayout layout) {
        return switch (layout.getFormat()) {
            case CHAMPIONSHIP -> roundRobin(layout.getSeedOrder());
            case CUP_WITH_GROUP_STAGE -> layout.getGroups().stream()
                    .flatMap(group -> roundRobin(group).stream()).toList();
            case CUP -> layout.getCupSlots().stream().filter(slot -> slot.size() == 2)
                    .map(slot -> new MatchPair(slot.getFirst(), slot.getLast())).toList();
        };
    }

    /**
     * Размещает все пары целиком внутри окон, учитывая занятость команд и стадионов.
     *
     * @param fixtures пары соперников из текущей жеребьёвки
     * @param venues стадионы и окна турнира
     * @param occupied матчи, уже занявшие нужные ресурсы
     * @param durationMinutes продолжительность каждого матча в минутах
     * @return бесконфликтные матчи по времени начала
     * @throws ScheduleRulesException при недопустимой продолжительности, конфликте
     *         или исчерпании бюджета перебора
     */
    public List<MatchPlacement> plan(
            List<MatchPair> fixtures, List<ScheduleVenue> venues,
            List<MatchPlacement> occupied, int durationMinutes
    ) {
        if (durationMinutes <= 0) {
            throw new ScheduleRulesException(Reason.INVALID_MATCH_DURATION);
        }
        if (fixtures.isEmpty()) {
            return List.of();
        }
        return new Search(Duration.ofMinutes(durationMinutes), occupied, searchBudget)
                .place(fixtures, venues);
    }

    private static List<MatchPair> roundRobin(List<Long> teams) {
        return IntStream.range(0, teams.size()).boxed()
                .flatMap(first -> IntStream.range(first + 1, teams.size())
                        .mapToObj(second -> new MatchPair(teams.get(first), teams.get(second))))
                .toList();
    }

    private static final class Search {

        private final Duration duration;
        private final List<MatchPlacement> occupied;
        private final List<MatchPlacement> chosen = new ArrayList<>();
        private final Set<MatchPair> placedPairs = new HashSet<>();
        private int remaining;

        private Search(Duration duration, List<MatchPlacement> occupied, int remaining) {
            this.duration = duration;
            this.occupied = occupied.stream()
                    .sorted(Comparator.comparing(MatchPlacement::getStart)).toList();
            this.remaining = remaining;
        }

        private List<MatchPlacement> place(List<MatchPair> fixtures, List<ScheduleVenue> venues) {
            List<ScheduleVenue> ordered = venues.stream()
                    .sorted(Comparator.comparingLong(ScheduleVenue::getStadiumId)).toList();
            Deque<Iterator<MatchPlacement>> alternatives = new ArrayDeque<>();
            alternatives.push(candidates(fixtures, ordered, Instant.MIN));
            while (!alternatives.isEmpty()) {
                var possibilities = alternatives.peek();
                if (possibilities.hasNext()) {
                    var next = possibilities.next();
                    chosen.add(next);
                    placedPairs.add(next.getPair());
                    if (chosen.size() == fixtures.size()) {
                        return List.copyOf(chosen);
                    }
                    alternatives.push(candidates(fixtures, ordered, next.getStart()));
                } else {
                    alternatives.pop();
                    if (!chosen.isEmpty()) {
                        placedPairs.remove(chosen.removeLast().getPair());
                    }
                }
            }
            throw new ScheduleRulesException(Reason.SCHEDULE_CONFLICT);
        }

        private Iterator<MatchPlacement> candidates(
                List<MatchPair> fixtures, List<ScheduleVenue> venues, Instant earliest
        ) {
            // Перебираем пары в порядке назначения. Сдвиг матча влево в этом порядке
            // освобождает ресурсы для следующих матчей и не закрывает их варианты.
            return fixtures.stream().filter(pair -> !placedPairs.contains(pair))
                    .flatMap(pair -> venues.stream().flatMap(venue -> venue.getWindows().stream()
                            .map(window -> fit(pair, venue.getStadiumId(), window, earliest))))
                    .filter(Objects::nonNull)
                    .iterator();
        }

        private MatchPlacement fit(
                MatchPair pair, long stadium, StadiumWindow window, Instant from
        ) {
            spend();
            Instant start = from.isAfter(window.getStart()) ? from : window.getStart();
            start = advancePast(chosen, pair, stadium, start);
            start = advancePast(occupied, pair, stadium, start);
            Instant end = start.plus(duration);
            return end.isAfter(window.getEnd())
                    ? null : new MatchPlacement(pair, stadium, start, end);
        }

        private Instant advancePast(
                List<MatchPlacement> bookings, MatchPair pair, long stadium, Instant from
        ) {
            Instant start = from;
            for (MatchPlacement booking : bookings) {
                spend();
                Instant end = start.plus(duration);
                if (!booking.getStart().isBefore(end)) {
                    break;
                }
                if (booking.overlaps(start, end)
                        && (booking.getStadiumId() == stadium
                            || pair.sharesTeam(booking.getPair()))) {
                    start = booking.getEnd();
                }
            }
            return start;
        }

        private void spend() {
            if (remaining <= 0) {
                throw new ScheduleRulesException(Reason.SCHEDULE_SEARCH_LIMIT);
            }
            remaining--;
        }
    }
}
