package ru.goalissimo.backend.tournaments.application.port.in;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentStadiumCommand;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;
import ru.goalissimo.backend.tournaments.application.exception.PublishedMatchWindowException;
import ru.goalissimo.backend.tournaments.application.exception.StadiumAccessException;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

/**
 * Входной порт управления площадками турнира.
 */
public interface TournamentStadiumsInPort {

    /**
     * Привязывает площадку и сохраняет первые окна в одной операции.
     *
     * @param userId учётная запись организатора турнира
     * @param tournamentId идентификатор турнира
     * @param command проверенные реквизиты и список окон, который может быть пустым
     * @return привязанная площадка с её доступностью для турнира
     */
    TournamentStadium create(
            long userId, long tournamentId, CreateTournamentStadiumCommand command
    );

    /**
     * Возвращает владельцу турнира его площадки.
     *
     * @param userId учётная запись организатора турнира
     * @param tournamentId идентификатор турнира
     * @return список площадок с окнами, пустой до первой привязки
     */
    List<TournamentStadium> list(long userId, long tournamentId);

    /**
     * Добавляет окно к связанной площадке и сохраняет прежние окна.
     *
     * @param userId учётная запись организатора турнира
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @param window новое окно доступности
     * @return площадка с текущим списком окон
     * @throws StadiumAccessException если стадион не связан с турниром
     */
    TournamentStadium addWindow(
            long userId, long tournamentId, long stadiumId, StadiumWindow window
    );

    /**
     * Изменяет общие реквизиты площадки, созданной организатором.
     *
     * @param userId учётная запись организатора турнира
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @param details новые реквизиты
     * @return площадка с новыми реквизитами и окнами турнира
     * @throws StadiumAccessException если площадка не связана с турниром, создана другим
     *         организатором или новые реквизиты совпадают с другими
     */
    TournamentStadium update(
            long userId, long tournamentId, long stadiumId, StadiumDetails details
    );

    /**
     * Заменяет или удаляет выбранное окно. При конфликте транзакция сохраняет прежние окна.
     *
     * @param userId учётная запись владельца турнира
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @param original обе исходные границы окна
     * @param replacement новые границы или null для удаления
     * @return площадка с актуальными окнами
     * @throws StadiumAccessException если исходное окно отсутствует
     * @throws PublishedMatchWindowException если опубликованный матч потерял бы покрытие
     */
    TournamentStadium changeWindow(
            long userId, long tournamentId, long stadiumId,
            StadiumWindow original, StadiumWindow replacement
    );
}
