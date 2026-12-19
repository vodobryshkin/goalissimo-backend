package ru.goalissimo.backend.users.infrastructure.adapter.in;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.users.application.dto.CoachRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.OrganizerRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.PlayerRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.RefereeRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.UserRegisterResult;
import ru.goalissimo.backend.users.application.port.in.UserRegisterInPort;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.OrganizerProfile;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
import ru.goalissimo.backend.users.domain.model.RefereeProfile;
import ru.goalissimo.backend.users.infrastructure.dto.web.UserRegisterRequest;
import ru.goalissimo.backend.users.infrastructure.dto.web.UserRegisterResponse;

/**
 * HTTP-операции с учётными записями.
 */
@RestController
public class UserRestController {

    /**
     * Путь регистрации для контроллера и конфигурации доступа.
     */
    public static final String REGISTER_PATH = "/api/v1/users/register";

    private final UserRegisterInPort inPort;

    /**
     * Создаёт контроллер регистрации.
     *
     * @param userRegisterInPort входной порт регистрации
     */
    public UserRestController(UserRegisterInPort userRegisterInPort) {
        this.inPort = userRegisterInPort;
    }

    /**
     * Регистрирует учётную запись.
     * Назначает ROLE_USER при любой успешной регистрации и дополнительно ROLE_ORGANIZER
     * при регистрации с requestedRole=ORGANIZER.
     *
     * @param request логин, пароль и данные выбранного профиля
     * @return 201 с идентификатором и логином, 400 при неверном запросе,
     *         404 при отсутствии команды или 409 при занятом логине либо адресе
     */
    @PostMapping(REGISTER_PATH)
    @ResponseStatus(HttpStatus.CREATED)
    public UserRegisterResponse register(@Valid @RequestBody UserRegisterRequest request) {
        UserRegisterResult result = switch (request.getRequestedRole()) {
            case null -> inPort.register(request.getUsername(), request.getPassword());
            case PLAYER -> registerPlayer(request);
            case COACH -> registerCoach(request);
            case REFEREE -> registerReferee(request);
            case ORGANIZER -> registerOrganizer(request);
        };
        return new UserRegisterResponse(result.getId(), result.getUsername());
    }

    private UserRegisterResult registerPlayer(UserRegisterRequest request) {
        var player = request.getPlayer();
        var profile = new PlayerProfile(
                player.getHeightMeters(), player.getWeightKilograms(), player.getHandedness()
        );
        return inPort.registerPlayer(new PlayerRegistrationCommand(
                request.getUsername(), request.getPassword(), request.getFullName(),
                request.getEmail(), request.getGender(), profile
        ));
    }

    private UserRegisterResult registerCoach(UserRegisterRequest request) {
        var coach = request.getCoach();
        var profile = new CoachProfile(
                coach.getTeamId(), coach.getQualificationLevel(), coach.getCoachesSince()
        );
        return inPort.registerCoach(new CoachRegistrationCommand(
                request.getUsername(), request.getPassword(), request.getFullName(),
                request.getEmail(), request.getGender(), profile
        ));
    }

    private UserRegisterResult registerReferee(UserRegisterRequest request) {
        var referee = request.getReferee();
        var profile = new RefereeProfile(
                referee.getQualificationLevel(), referee.getRefereeSince()
        );
        return inPort.registerReferee(new RefereeRegistrationCommand(
                request.getUsername(), request.getPassword(), request.getFullName(),
                request.getEmail(), request.getGender(), profile
        ));
    }

    private UserRegisterResult registerOrganizer(UserRegisterRequest request) {
        var organizer = request.getOrganizer();
        var profile = new OrganizerProfile(
                organizer.getContactEmail(), organizer.getContactPhone()
        );
        return inPort.registerOrganizer(new OrganizerRegistrationCommand(
                request.getUsername(), request.getPassword(), request.getFullName(),
                request.getEmail(), request.getGender(), profile
        ));
    }
}
