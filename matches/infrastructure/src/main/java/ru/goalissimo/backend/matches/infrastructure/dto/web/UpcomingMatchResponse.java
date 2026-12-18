package ru.goalissimo.backend.matches.infrastructure.dto.web;

import java.time.Instant;

/**
 * Карточка ближайшего матча.
 *
 * @param id идентификатор матча
 * @param tournament турнир
 * @param firstTeam первая команда
 * @param secondTeam вторая команда
 * @param stadium стадион
 * @param start запланированное время начала в UTC
 * @param end запланированное время окончания в UTC
 */
public record UpcomingMatchResponse(
        long id, UpcomingMatchReference tournament, UpcomingMatchReference firstTeam,
        UpcomingMatchReference secondTeam, UpcomingMatchReference stadium,
        Instant start, Instant end
) {
}
