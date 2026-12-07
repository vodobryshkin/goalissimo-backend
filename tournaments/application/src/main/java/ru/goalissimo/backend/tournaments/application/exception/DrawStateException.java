package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;
import lombok.Getter;

/**
 * Отклоняет действие, недоступное в текущем состоянии жеребьёвки.
 */
@Getter
public final class DrawStateException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Reason reason;

    /**
     * Создаёт отказ операции с жеребьёвкой.
     *
     * @param reason код причины отказа
     */
    public DrawStateException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    /**
     * Причины отказа при работе с черновиками и результатом жеребьёвки.
     */
    public enum Reason {

        /**
         * Жеребьёвка ещё не подготовлена.
         */
        DRAW_NOT_FOUND,

        /**
         * Список команд или версия жеребьёвки уже изменились.
         */
        DRAW_STALE,

        /**
         * Перед утверждением результата нужно подтвердить корзины.
         */
        DRAW_POTS_CONFIRMATION_REQUIRED,

        /**
         * Эта жеребьёвка проводится без корзин.
         */
        DRAW_POTS_NOT_PREPARED,

        /**
         * Подтверждённая жеребьёвка фиксирует список команд.
         */
        DRAW_ALREADY_CONFIRMED
    }
}
