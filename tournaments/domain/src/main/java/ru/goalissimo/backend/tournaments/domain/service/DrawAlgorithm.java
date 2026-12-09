package ru.goalissimo.backend.tournaments.domain.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.random.RandomGenerator;
import ru.goalissimo.backend.tournaments.domain.exception.DrawRulesException;
import ru.goalissimo.backend.tournaments.domain.exception.DrawRulesException.Reason;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/**
 * Распределяет команды в соответствии с форматом турнира.
 */
public final class DrawAlgorithm {

    private final RandomGenerator random;

    /**
     * Создаёт алгоритм с источником случайности.
     *
     * @param random источник случайности жеребьёвки
     */
    public DrawAlgorithm(RandomGenerator random) {
        this.random = random;
    }

    /**
     * Формирует корзины по убыванию рейтинга, при равенстве по идентификатору команды.
     *
     * @param tournament турнир с групповым этапом
     * @param participants идентификаторы уникальных команд турнира
     * @param ratings оценки ровно для этих команд
     * @return корзины в порядке посева
     * @throws DrawRulesException если формат, число команд или рейтинги не допускают корзины
     */
    public List<List<Long>> preparePots(
            Tournament tournament, List<Long> participants, Map<Long, Integer> ratings
    ) {
        if (tournament.getFormat() != TournamentFormat.CUP_WITH_GROUP_STAGE) {
            throw new DrawRulesException(Reason.DRAW_POTS_UNSUPPORTED);
        }
        validateCapacity(tournament, participants.size());
        if (!ratings.keySet().equals(new HashSet<>(participants))
                || ratings.values().stream().anyMatch(Objects::isNull)) {
            throw new DrawRulesException(Reason.DRAW_INVALID_RATINGS);
        }
        var ordered = participants.stream()
                .sorted(Comparator.<Long>comparingInt(ratings::get).reversed()
                        .thenComparingLong(Long::longValue))
                .toList();
        int groupCount = tournament.getGroupCount();
        List<List<Long>> pots = new ArrayList<>();
        for (int start = 0; start < ordered.size(); start += groupCount) {
            int length = Math.min(groupCount, ordered.size() - start);
            pots.add(List.copyOf(ordered.subList(start, start + length)));
        }
        return List.copyOf(pots);
    }

    /**
     * Строит посев чемпионата, пары первого раунда кубка или группы.
     *
     * @param tournament турнир с параметрами формата
     * @param participants идентификаторы уникальных команд турнира
     * @param pots подтверждённые корзины группового формата или пустой список
     * @return распределение команд
     * @throws DrawRulesException если команд недостаточно
     */
    public DrawLayout draw(Tournament tournament, List<Long> participants, List<List<Long>> pots) {
        validateCapacity(tournament, participants.size());
        var format = tournament.getFormat();
        return switch (format) {
            case CHAMPIONSHIP -> new DrawLayout(
                    format, shuffled(participants), List.of(), List.of());
            case CUP -> new DrawLayout(
                    format, List.of(), cupSlots(shuffled(participants)), List.of());
            case CUP_WITH_GROUP_STAGE -> new DrawLayout(format, List.of(), List.of(),
                    groups(tournament.getGroupCount(),
                            pots.isEmpty() ? List.of(participants) : pots));
        };
    }

    private static void validateCapacity(Tournament tournament, int teamCount) {
        var groupCount = tournament.getGroupCount();
        if (teamCount < 2 || (groupCount != null && groupCount > teamCount / 2)) {
            throw new DrawRulesException(Reason.DRAW_INSUFFICIENT_TEAMS);
        }
    }

    private static List<List<Long>> cupSlots(List<Long> teams) {
        int slots = Integer.highestOneBit(teams.size() - 1);
        int paired = teams.size() - slots;
        List<List<Long>> result = new ArrayList<>(slots);
        int start = 0;
        for (int slot = 0; slot < slots; slot++) {
            int end = start + (slot < paired ? 2 : 1);
            result.add(teams.subList(start, end));
            start = end;
        }
        return result;
    }

    private List<List<Long>> groups(int count, List<List<Long>> pots) {
        List<List<Long>> result = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            result.add(new ArrayList<>());
        }
        // Курсор продолжается между корзинами, включая последнюю неполную корзину.
        int next = 0;
        for (var pot : pots) {
            for (long teamId : shuffled(pot)) {
                result.get(next++ % count).add(teamId);
            }
        }
        return result;
    }

    private List<Long> shuffled(List<Long> teams) {
        var copy = new ArrayList<>(teams);
        Collections.shuffle(copy, random);
        return copy;
    }
}
