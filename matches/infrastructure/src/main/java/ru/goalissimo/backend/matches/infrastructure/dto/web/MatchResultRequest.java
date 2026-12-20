package ru.goalissimo.backend.matches.infrastructure.dto.web;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;
import ru.goalissimo.backend.matches.domain.model.MatchOutcome;

/**
 * Итоговый результат матча.
 */
@Data
public final class MatchResultRequest {

    /**
     * Число голов первой команды с учётом автоголов.
     */
    @NotNull
    @PositiveOrZero
    private final Integer firstTeamScore;

    /**
     * Число голов второй команды с учётом автоголов.
     */
    @NotNull
    @PositiveOrZero
    private final Integer secondTeamScore;

    /**
     * Исход матча, согласованный с игровым счётом.
     */
    @NotNull
    private final MatchOutcome result;

    /**
     * Принимает исход по имени enum, исключая выбор по числовому порядку.
     *
     * @param firstTeamScore игровой счёт первой команды
     * @param secondTeamScore игровой счёт второй команды
     * @param result имя исхода
     * @return запрос на фиксацию результата
     */
    @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
    public static MatchResultRequest fromJson(
            @JsonProperty("firstTeamScore") Integer firstTeamScore,
            @JsonProperty("secondTeamScore") Integer secondTeamScore,
            @JsonProperty("result") String result
    ) {
        var outcome = result == null ? null : MatchOutcome.valueOf(result);
        return new MatchResultRequest(firstTeamScore, secondTeamScore, outcome);
    }
}
