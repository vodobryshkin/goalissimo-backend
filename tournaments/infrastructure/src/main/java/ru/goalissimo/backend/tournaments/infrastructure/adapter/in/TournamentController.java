package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentCommand;
import ru.goalissimo.backend.tournaments.application.port.in.CreateTournamentInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.CreateTournamentRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.CreateTournamentResponse;

/**
 * HTTP-операции с футбольными турнирами.
 */
@RestController
public class TournamentController {

    private final CreateTournamentInPort tournaments;

    /**
     * Создаёт контроллер турниров.
     *
     * @param tournaments сценарий создания турнира
     */
    public TournamentController(CreateTournamentInPort tournaments) {
        this.tournaments = tournaments;
    }

    /**
     * Создаёт футбольный турнир от имени текущего организатора.
     *
     * @param request параметры нового турнира
     * @param userId идентификатор пользователя из проверенного JWT
     * @return 201 с идентификатором и параметрами турнира, 400 при некорректных данных,
     *         401 при недействительном JWT или 403 при отсутствии роли или профиля организатора
     * @ignoreParams userId
     */
    @PostMapping("/api/v1/tournaments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROLE_ORGANIZER')")
    public CreateTournamentResponse create(
            @Valid @RequestBody CreateTournamentRequest request,
            @AuthenticationPrincipal(expression = "claims['user_id']") Number userId
    ) {
        var command = new CreateTournamentCommand(
                request.getTitle(), request.getDescription(), request.getPlayersPerTeam(),
                request.getPlannedTeamCount(), request.getFormat(), request.getGroupCount(),
                request.getStartDate());
        var created = tournaments.create(userId.longValue(), command);
        var tournament = created.getTournament();
        return new CreateTournamentResponse(
                created.getId(), tournament.getTitle(), tournament.getDescription(),
                tournament.getPlayersPerTeam(), tournament.getPlannedTeamCount(),
                tournament.getFormat(), tournament.getGroupCount(), tournament.getStartDate());
    }
}
