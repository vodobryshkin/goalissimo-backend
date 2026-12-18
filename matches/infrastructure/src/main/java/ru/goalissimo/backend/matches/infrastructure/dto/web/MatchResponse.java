package ru.goalissimo.backend.matches.infrastructure.dto.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import ru.goalissimo.backend.matches.domain.model.MatchScore;

/**
 * Карточка опубликованного матча.
 *
 * @param id идентификатор матча
 * @param tournament турнир
 * @param firstTeam первая команда
 * @param secondTeam вторая команда
 * @param stadium стадион
 * @param start запланированное время начала в UTC
 * @param end запланированное время окончания в UTC
 * @param score итоговый счёт, если он подтверждён и доступен в выдаче
 */
public record MatchResponse(
        long id, MatchReference tournament, MatchReference firstTeam,
        MatchReference secondTeam, MatchReference stadium,
        Instant start, Instant end, @JsonInclude(JsonInclude.Include.NON_NULL) MatchScore score
) {
}
