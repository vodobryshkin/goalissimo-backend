package ru.goalissimo.backend.matches.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.matches.application.port.in.AssignMatchRefereeInPort;
import ru.goalissimo.backend.matches.infrastructure.dto.web.MatchRefereeRequest;

/**
 * Назначение судьи матча организатором турнира.
 */
@RestController
public class MatchRefereeController {

    private final AssignMatchRefereeInPort assignments;

    /**
     * Создаёт контроллер назначения судей.
     *
     * @param assignments сценарий назначения
     */
    public MatchRefereeController(AssignMatchRefereeInPort assignments) {
        this.assignments = assignments;
    }

    /**
     * Назначает или заменяет судью матча своего турнира.
     *
     * @apiNote Владелец турнира с ROLE_ORGANIZER передаёт ID профиля судьи из referees.
     *     Успех, включая повторное назначение, возвращает 204 без тела.
     *     Неверный запрос возвращает 400, отсутствие JWT — 401, отсутствие прав — 403,
     *     неизвестный матч или профиль — 404, профиль без ROLE_REFEREE — 409.
     * @param matchId идентификатор опубликованного матча
     * @param request идентификатор назначаемого профиля судьи
     * @param jwt проверенный токен организатора
     * @ignoreParams jwt
     */
    @PutMapping(
            value = "/api/v1/matches/{matchId}/referee", consumes = MediaType.APPLICATION_JSON_VALUE
    )
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assign(
            @PathVariable("matchId") @Positive long matchId,
            @Valid @RequestBody MatchRefereeRequest request, @AuthenticationPrincipal Jwt jwt
    ) {
        assignments.assign(matchId, JwtMatchEditor.from(jwt), request.getRefereeId());
    }
}
