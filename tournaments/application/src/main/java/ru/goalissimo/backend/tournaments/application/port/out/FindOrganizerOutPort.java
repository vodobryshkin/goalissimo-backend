package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.Optional;

/**
 * Исходящий порт поиска профиля организатора.
 */
@FunctionalInterface
public interface FindOrganizerOutPort {

    /**
     * Возвращает идентификатор профиля организатора по учётной записи.
     *
     * @param userId идентификатор пользователя
     * @return идентификатор профиля или пустой результат, если профиль отсутствует
     */
    Optional<Long> findIdByUserId(long userId);
}
