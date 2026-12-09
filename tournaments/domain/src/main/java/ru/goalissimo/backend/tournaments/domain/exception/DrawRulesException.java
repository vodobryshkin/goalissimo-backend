package ru.goalissimo.backend.tournaments.domain.exception;

import java.io.Serial;
import lombok.Getter;

/**
 * Отклоняет жеребьёвку, если параметры не позволяют распределить команды.
 */
@Getter
public final class DrawRulesException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Reason reason;

    /**
     * Создаёт исключение для нарушенного правила.
     *
     * @param reason код ошибки жеребьёвки
     */
    public DrawRulesException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    /**
     * Причины отказа при расчёте жеребьёвки.
     */
    public enum Reason {

        /**
         * Для турнира или его групп недостаточно команд.
         */
        DRAW_INSUFFICIENT_TEAMS,

        /**
         * Рейтинг указан не для всех участников или указан для чужой команды.
         */
        DRAW_INVALID_RATINGS,

        /**
         * Формат турнира не предусматривает корзины.
         */
        DRAW_POTS_UNSUPPORTED
    }
}
