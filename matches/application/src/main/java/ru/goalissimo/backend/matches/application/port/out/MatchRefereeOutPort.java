package ru.goalissimo.backend.matches.application.port.out;

import java.util.Optional;

/**
 * Хранилище назначений судей на матчи.
 */
public interface MatchRefereeOutPort {

    /**
     * Выполняет проверку прав и замену судьи в одной транзакции с откатом при отказе.
     *
     * @param operation операция назначения
     */
    void inWriteTransaction(Runnable operation);

    /**
     * Блокирует матч до завершения транзакции и читает владельца турнира.
     *
     * @param matchId идентификатор матча
     * @return идентификатор пользователя или пустой результат для неизвестного матча
     */
    Optional<Long> lockMatchOwner(long matchId);

    /**
     * Проверяет действующую роль пользователя, которому принадлежит профиль.
     *
     * @param refereeId идентификатор профиля судьи
     * @return наличие роли ROLE_REFEREE или пустой результат для неизвестного профиля
     */
    Optional<Boolean> findRefereeRole(int refereeId);

    /**
     * Сохраняет назначение заблокированного матча.
     *
     * @param matchId идентификатор матча
     * @param refereeId идентификатор профиля судьи
     */
    void assign(long matchId, int refereeId);
}
