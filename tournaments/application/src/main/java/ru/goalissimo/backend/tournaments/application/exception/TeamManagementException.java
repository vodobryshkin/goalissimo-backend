package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;
import lombok.Getter;

/**
 * Отклоняет операцию с командой по указанной причине.
 */
@Getter
public final class TeamManagementException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Reason reason;

    /**
     * Создаёт ошибку операции с командой.
     *
     * @param reason причина отказа
     */
    public TeamManagementException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    /**
     * Коды отказов при работе с командами.
     */
    public enum Reason {

        /**
         * Команда отсутствует.
         */
        TEAM_NOT_FOUND,

        /**
         * У пользователя отсутствует профиль тренера.
         */
        COACH_NOT_FOUND,

        /**
         * Пользователь не является подтверждённым тренером команды.
         */
        TEAM_COACH_REQUIRED,

        /**
         * Указанный футболист отсутствует.
         */
        PLAYER_NOT_FOUND,

        /**
         * Команда не включена в выбранный турнир.
         */
        TOURNAMENT_TEAM_NOT_PARTICIPATING,

        /**
         * В составе недостаточно футболистов для утверждения.
         */
        TEAM_ROSTER_TOO_SMALL
    }
}
