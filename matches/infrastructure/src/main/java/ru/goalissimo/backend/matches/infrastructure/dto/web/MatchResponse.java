package ru.goalissimo.backend.matches.infrastructure.dto.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import lombok.Data;
import ru.goalissimo.backend.matches.domain.model.MatchScore;

/**
 * Карточка опубликованного матча.
 */
@Data
public final class MatchResponse {

    /**
     * Идентификатор матча.
     */
    private final long id;

    /**
     * Турнир.
     */
    private final MatchReference tournament;

    /**
     * Первая команда.
     */
    private final MatchReference firstTeam;

    /**
     * Вторая команда.
     */
    private final MatchReference secondTeam;

    /**
     * Стадион.
     */
    private final MatchReference stadium;

    /**
     * Идентификатор профиля судьи (referees.referee_id) или null до назначения.
     */
    private final Long refereeId;

    /**
     * Запланированное время начала в UTC.
     */
    private final Instant start;

    /**
     * Запланированное время окончания в UTC.
     */
    private final Instant end;

    /**
     * Подтверждённый итоговый счёт завершённого матча.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final MatchScore score;
}
