package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.StadiumEntity;

/**
 * Хранит площадки турниров и окна доступности.
 */
public interface StadiumRepository extends JpaRepository<StadiumEntity, Long> {

    /**
     * Имя параметра идентификатора турнира.
     */
    String TOURNAMENT_PARAM = "tournament";

    /**
     * Имя параметра идентификатора стадиона.
     */
    String STADIUM_PARAM = "stadium";

    /**
     * Привязывает новую или существующую площадку к турниру и возвращает её ID.
     */
    @Query(value =
            """
            WITH saved AS (
                INSERT INTO stadiums AS existing (organizer_id, title, city, address, capacity)
                VALUES (:organizer, :title, :city, :address, :capacity)
                ON CONFLICT (lower(title), lower(city), lower(address))
                DO UPDATE SET title = existing.title
                RETURNING stadium_id
            ), linked AS (
                INSERT INTO tournament_stadiums (tournament_id, stadium_id)
                SELECT :tournament, stadium_id FROM saved
                ON CONFLICT (tournament_id, stadium_id) DO NOTHING
            )
            SELECT stadium_id FROM saved
            """, nativeQuery = true)
    long attach(
            @Param(TOURNAMENT_PARAM) long tournament,
            @Param("organizer") long organizer,
            @Param("title") String title,
            @Param("city") String city,
            @Param("address") String address,
            @Param("capacity") Integer capacity
    );

    /**
     * Проверяет наличие площадки в турнире.
     */
    @Query(value =
            """
            SELECT EXISTS (
                SELECT 1 FROM tournament_stadiums
                WHERE tournament_id = :tournament AND stadium_id = :stadium
            )
            """, nativeQuery = true)
    boolean isAttached(
            @Param(TOURNAMENT_PARAM) long tournament,
            @Param(STADIUM_PARAM) long stadium
    );

    /**
     * При stadium = null возвращает окна всех площадок турнира. Окна площадки упорядочены по
     * времени.
     */
    @Query(value =
            """
            SELECT s.stadium_id, s.title, s.city, s.address, s.capacity, w.start_time, w.end_time
            FROM tournament_stadiums t
            JOIN stadiums s ON s.stadium_id = t.stadium_id
            LEFT JOIN stadium_slots w
                ON w.tournament_id = t.tournament_id AND w.stadium_id = t.stadium_id
            WHERE t.tournament_id = :tournament
                AND (CAST(:stadium AS bigint) IS NULL OR s.stadium_id = :stadium)
            ORDER BY s.stadium_id, w.start_time, w.end_time
            """, nativeQuery = true)
    List<StadiumWindowRow> findWindows(
            @Param(TOURNAMENT_PARAM) long tournament,
            @Param(STADIUM_PARAM) Long stadium
    );

    /**
     * Добавляет интервал доступности площадки при его отсутствии.
     */
    @Modifying
    @Query(value =
            """
            INSERT INTO stadium_slots (tournament_id, stadium_id, start_time, end_time)
            VALUES (:tournament, :stadium, :start, :end)
            ON CONFLICT (tournament_id, stadium_id, start_time, end_time) DO NOTHING
            """, nativeQuery = true)
    void appendWindow(
            @Param(TOURNAMENT_PARAM) long tournament,
            @Param(STADIUM_PARAM) long stadium,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    /**
     * Обновляет площадку владельца. Возвращает число обновлённых строк.
     */
    @Modifying
    @Query(value =
            """
            UPDATE StadiumEntity s SET s.title = :title, s.city = :city,
                s.address = :address, s.capacity = :capacity
            WHERE s.id = :stadium AND s.organizerId = :organizer
            """)
    int updateDetails(
            @Param(STADIUM_PARAM) long stadium,
            @Param("organizer") long organizer,
            @Param("title") String title,
            @Param("city") String city,
            @Param("address") String address,
            @Param("capacity") Integer capacity
    );

    /**
     * Блокирует площадки по возрастанию ID.
     */
    @Query(value =
            """
            SELECT stadium_id FROM stadiums
            WHERE stadium_id IN (:ids) ORDER BY stadium_id FOR NO KEY UPDATE
            """, nativeQuery = true)
    List<Long> lockStadiums(@Param("ids") List<Long> ids);

    /**
     * Удаляет окно по исходным границам в выбранном турнире.
     *
     * @param tournament идентификатор турнира
     * @param stadium идентификатор стадиона
     * @param start сохранённое начало
     * @param end сохранённое окончание
     * @return число удалённых окон, ноль при отсутствии окна
     */
    @Modifying
    @Query(value =
            """
            DELETE FROM stadium_slots WHERE tournament_id = :tournament AND stadium_id = :stadium
                AND start_time = :start AND end_time = :end
            """, nativeQuery = true)
    int removeWindow(
            @Param(TOURNAMENT_PARAM) long tournament,
            @Param(STADIUM_PARAM) long stadium,
            @Param("start") Instant start,
            @Param("end") Instant end
    );
}
