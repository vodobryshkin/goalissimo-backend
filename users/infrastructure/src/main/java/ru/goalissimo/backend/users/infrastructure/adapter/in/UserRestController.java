package ru.goalissimo.backend.users.infrastructure.adapter.in;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.users.application.dto.PlayerRegistrationCommand;
import ru.goalissimo.backend.users.application.dto.UserRegisterResult;
import ru.goalissimo.backend.users.application.port.in.UserRegisterInPort;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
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
     *
     * @param request логин, пароль и данные выбранного профиля
     * @return 201 с идентификатором и логином, 400 при неверном запросе или 409 при занятом логине
     */
    @PostMapping(REGISTER_PATH)
    @ResponseStatus(HttpStatus.CREATED)
    public UserRegisterResponse register(@Valid @RequestBody UserRegisterRequest request) {
        UserRegisterResult result;
        if (request.getRequestedRole() == null) {
            result = inPort.register(request.getUsername(), request.getPassword());
        } else {
            var player = request.getPlayer();
            result = inPort.registerPlayer(new PlayerRegistrationCommand(
                    request.getUsername(), request.getPassword(), request.getFullName(),
                    request.getEmail(), request.getGender(),
                    new PlayerProfile(player.getHeightMeters(), player.getWeightKilograms(),
                            player.getHandedness())
            ));
        }
        return new UserRegisterResponse(result.getId(), result.getUsername());
    }
}
