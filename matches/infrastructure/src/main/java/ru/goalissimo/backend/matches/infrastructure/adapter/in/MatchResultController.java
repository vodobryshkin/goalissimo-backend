package ru.goalissimo.backend.matches.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.matches.application.exception.MatchResultException;
import ru.goalissimo.backend.matches.application.port.in.ConfirmMatchResultInPort;
import ru.goalissimo.backend.matches.infrastructure.dto.web.MatchResultRequest;

/**
 * Фиксация результата матча.
 */
@RestController
public class MatchResultController {

    /**
     * Путь для фиксации результата матча.
     */
    public static final String RESULT_PATH = "/api/v1/matches/{matchId}/result";

    private final ConfirmMatchResultInPort results;

    /** Создаёт контроллер подтверждения результата. */
    public MatchResultController(ConfirmMatchResultInPort results) {
        this.results = results;
    }

    /**
     * Фиксирует или исправляет итоговый результат после окончания матча.
     *
     * @apiNote Доступно владельцу турнира или назначенному судье. Обязательны оба значения
     *     игрового счёта и исход result. Счёт должен совпасть с голами в протоколе.
     *     Автогол засчитывается команде соперника. Для победы в основное или дополнительное
     *     время у победителя должно быть больше голов, для ничьей или победы по пенальти
     *     счёт должен быть равным. При успехе возвращается 204. Несоответствие исхода счёту
     *     даёт 400, расхождение счёта с голами или гол без однозначной команды — 409.
     * @param matchId идентификатор опубликованного матча
     * @param request итоговый счёт первой и второй команд и исход матча
     * @param jwt проверенный токен пользователя
     * @ignoreParams jwt
     */
    @PutMapping(value = RESULT_PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(
            @PathVariable("matchId") @Positive long matchId,
            @Valid @RequestBody MatchResultRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        results.confirm(
                matchId, JwtMatchEditor.from(jwt),
                request.firstTeamScore(), request.secondTeamScore(), request.result());
    }

    /** Преобразует ошибки подтверждения результата в HTTP-ответы. */
    @ExceptionHandler(MatchResultException.class)
    public ProblemDetail resultError(MatchResultException exception) {
        var status = switch (exception.getReason()) {
            case MATCH_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case MATCH_RESULT_FORBIDDEN -> HttpStatus.FORBIDDEN;
            case INVALID_MATCH_SCORE, MATCH_SCORE_OUTCOME_MISMATCH -> HttpStatus.BAD_REQUEST;
            case MATCH_NOT_ENDED, MATCH_GOAL_TEAM_UNRESOLVED, MATCH_RESULT_SCORE_MISMATCH ->
                    HttpStatus.CONFLICT;
        };
        return ProblemDetail.forStatusAndDetail(status, exception.getMessage());
    }
}
