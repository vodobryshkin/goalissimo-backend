package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;
import lombok.Getter;

/**
 * Указывает опубликованный матч, который потерял бы доступное окно.
 */
@Getter
public final class PublishedMatchWindowException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final long matchId;

    /**
     * Создаёт конфликт с идентификатором затронутого матча.
     *
     * @param matchId идентификатор опубликованного матча
     */
    public PublishedMatchWindowException(long matchId) {
        super("PUBLISHED_MATCH_OUTSIDE_WINDOW");
        this.matchId = matchId;
    }
}
