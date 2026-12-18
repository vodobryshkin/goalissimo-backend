package ru.goalissimo.backend.matches.application.port.in;

import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.exception.MatchRefereeException;

/**
 * Назначение судьи опубликованного матча.
 */
@FunctionalInterface
public interface AssignMatchRefereeInPort {

    /**
     * Назначает или заменяет судью матча по запросу владельца турнира.
     *
     * @param matchId идентификатор матча
     * @param editor пользователь и его роли из проверенного токена
     * @param refereeId идентификатор профиля судьи в referees
     * @throws MatchRefereeException если матч или профиль отсутствует, у профиля нет роли
     *     судьи или запрос выполнил пользователь без прав организатора этого турнира
     */
    void assign(long matchId, MatchEditor editor, int refereeId);
}
