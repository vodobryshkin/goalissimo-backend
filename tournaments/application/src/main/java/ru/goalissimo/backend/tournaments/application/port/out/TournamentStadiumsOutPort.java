package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.List;
import java.util.Optional;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

/**
 * Исходящий порт хранения площадок, привязок и доступности.
 */
public interface TournamentStadiumsOutPort {

    /**
     * Привязывает к турниру общую площадку, создавая её при отсутствии.
     *
     * @param tournamentId идентификатор турнира
     * @param organizerId профиль создателя новой площадки
     * @param details реквизиты для поиска или создания площадки
     * @return общий идентификатор площадки
     */
    long attach(long tournamentId, long organizerId, StadiumDetails details);

    /**
     * Проверяет привязку стадиона к турниру.
     *
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @return признак существующей привязки
     */
    boolean isAttached(long tournamentId, long stadiumId);

    /**
     * Возвращает привязанные площадки и окна турнира.
     *
     * @param tournamentId идентификатор турнира
     * @return площадки или пустой список, если привязок нет
     */
    List<TournamentStadium> findAll(long tournamentId);

    /**
     * Возвращает одну связанную площадку с окнами турнира.
     *
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @return площадка или пустой результат, если привязки нет
     */
    Optional<TournamentStadium> find(long tournamentId, long stadiumId);

    /**
     * Сохраняет окна связанной площадки, пропуская точные повторы.
     *
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор привязанного стадиона
     * @param windows окна для добавления
     */
    void append(long tournamentId, long stadiumId, List<StadiumWindow> windows);

    /**
     * Изменяет реквизиты площадки, принадлежащей указанному организатору.
     *
     * @param stadiumId идентификатор существующей площадки
     * @param organizerId профиль организатора
     * @param details новые реквизиты
     * @return true после сохранения или false, если площадка принадлежит другому организатору
     */
    boolean updateDetails(long stadiumId, long organizerId, StadiumDetails details);

    /**
     * Удаляет окно по полному составному ключу.
     *
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @param window исходные границы
     * @return true, если окно существовало и было удалено
     */
    boolean removeWindow(long tournamentId, long stadiumId, StadiumWindow window);
}
