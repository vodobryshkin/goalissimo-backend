package ru.goalissimo.backend.users.application.port.in;

import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.application.dto.UserSessionResult;
import ru.goalissimo.backend.users.application.exception.InvalidRefreshToken;

/**
 * Управляет сеансами с обновляемыми токенами.
 */
public interface UserSessionInPort {

    /**
     * Открывает отдельный сеанс для пользователя, подтвердившего учётные данные.
     *
     * @param user результат входа
     * @return данные пользователя и секрет обновления
     */
    UserSessionResult open(UserLoginResult user);

    /**
     * Обновляет сеанс, заменяет секрет и получает актуальные роли.
     *
     * @param refreshToken текущий секрет обновления
     * @return актуальные данные пользователя и новый секрет обновления
     * @throws InvalidRefreshToken если сеанс недоступен или секрет уже использован
     */
    UserSessionResult refresh(String refreshToken);

    /**
     * Завершает сеанс, которому принадлежит секрет обновления.
     *
     * @param refreshToken секрет обновления текущего сеанса
     * @throws InvalidRefreshToken если действующий сеанс не найден
     */
    void logout(String refreshToken);
}
