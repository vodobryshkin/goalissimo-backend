package ru.goalissimo.backend.matches.application.port.out;

import java.time.Instant;
import java.util.Optional;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.domain.model.MatchGoalTotals;
import ru.goalissimo.backend.matches.domain.model.MatchOutcome;

/** Читает данные для проверки и сохраняет подтверждённый результат. */
public interface MatchResultOutPort {

    /** Выполняет все проверки и запись результата в одной транзакции. */
    void inWriteTransaction(Runnable operation);

    /** Блокирует опубликованный матч и возвращает актуальное время окончания. */
    Optional<Instant> lockMatchEnd(long matchId);

    /** Проверяет роль и право пользователя редактировать данные матча. */
    boolean canEdit(long matchId, MatchEditor editor);

    /** Подсчитывает голы по командам и события с неопределённой командой. */
    MatchGoalTotals countGoals(long matchId);

    /** Сохраняет счёт, исход и время подтверждения. */
    void confirm(
            long matchId, int firstTeamScore, int secondTeamScore,
            MatchOutcome outcome, Instant confirmedAt
    );
}
