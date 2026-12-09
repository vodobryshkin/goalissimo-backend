package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;
import ru.goalissimo.backend.tournaments.application.exception.StadiumAccessException;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentStadiumsOutPort;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

/**
 * Хранит общие реквизиты площадок и окна доступности каждого турнира в PostgreSQL.
 */
@Repository
public class TournamentStadiumsJdbcAdapter implements TournamentStadiumsOutPort {

    private static final String TOURNAMENT = "tournament";
    private static final String STADIUM = "stadium";
    private static final String ORGANIZER = "organizer";
    private static final String SELECT_STADIUMS =
            """
            SELECT s.stadium_id, s.title, s.city, s.address, s.capacity, w.start_time, w.end_time
            FROM tournament_stadiums t
            JOIN stadiums s ON s.stadium_id = t.stadium_id
            LEFT JOIN stadium_slots w
                ON w.tournament_id = t.tournament_id AND w.stadium_id = t.stadium_id
            WHERE t.tournament_id = :tournament
            """;
    private static final String ORDER_STADIUMS = " ORDER BY s.stadium_id, w.start_time, w.end_time";

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер хранения стадионов.
     *
     * @param jdbc клиент PostgreSQL
     */
    public TournamentStadiumsJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long attach(long tournamentId, long organizerId, StadiumDetails details) {
        // Обновление без изменения реквизитов возвращает текущий ID и при параллельной привязке.
        return bindDetails(jdbc.sql(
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
                """), details)
                .param(ORGANIZER, organizerId)
                .param(TOURNAMENT, tournamentId)
                .query(Long.class)
                .single();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isAttached(long tournamentId, long stadiumId) {
        return jdbc.sql(
                """
                SELECT EXISTS (
                    SELECT 1 FROM tournament_stadiums
                    WHERE tournament_id = :tournament AND stadium_id = :stadium
                )
                """)
                .param(TOURNAMENT, tournamentId)
                .param(STADIUM, stadiumId)
                .query(Boolean.class)
                .single();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TournamentStadium> findAll(long tournamentId) {
        return jdbc.sql(SELECT_STADIUMS + ORDER_STADIUMS)
                .param(TOURNAMENT, tournamentId)
                .query(TournamentStadiumsJdbcAdapter::readStadiums);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<TournamentStadium> find(long tournamentId, long stadiumId) {
        return jdbc.sql(SELECT_STADIUMS + " AND s.stadium_id = :stadium" + ORDER_STADIUMS)
                .param(TOURNAMENT, tournamentId)
                .param(STADIUM, stadiumId)
                .query(TournamentStadiumsJdbcAdapter::readStadiums)
                .stream()
                .findFirst();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void append(long tournamentId, long stadiumId, List<StadiumWindow> windows) {
        for (StadiumWindow window : windows) {
            jdbc.sql(
                    """
                    INSERT INTO stadium_slots (tournament_id, stadium_id, start_time, end_time)
                    VALUES (:tournament, :stadium, :start, :end)
                    ON CONFLICT (tournament_id, stadium_id, start_time, end_time) DO NOTHING
                    """)
                    .param(TOURNAMENT, tournamentId)
                    .param(STADIUM, stadiumId)
                    .param("start", window.getStart().atOffset(ZoneOffset.UTC))
                    .param("end", window.getEnd().atOffset(ZoneOffset.UTC))
                    .update();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateDetails(long stadiumId, long organizerId, StadiumDetails details) {
        try {
            return bindDetails(jdbc.sql(
                    """
                    UPDATE stadiums SET title = :title, city = :city,
                        address = :address, capacity = :capacity
                    WHERE stadium_id = :stadium AND organizer_id = :organizer
                    """), details)
                    .param(STADIUM, stadiumId)
                    .param(ORGANIZER, organizerId)
                    .update() == 1;
        } catch (DuplicateKeyException exception) {
            throw new StadiumAccessException(
                    StadiumAccessException.Reason.STADIUM_IDENTITY_CONFLICT, exception);
        }
    }

    private static JdbcClient.StatementSpec bindDetails(
            JdbcClient.StatementSpec statement, StadiumDetails details
    ) {
        return statement.param("title", details.getTitle())
                .param("city", details.getCity())
                .param("address", details.getAddress())
                .param("capacity", details.getCapacity(), Types.INTEGER);
    }

    private static List<TournamentStadium> readStadiums(ResultSet rows) throws SQLException {
        List<TournamentStadium> stadiums = new ArrayList<>();
        TournamentStadium entry = null;
        while (rows.next()) {
            long id = rows.getLong("stadium_id");
            if (entry == null || entry.getStadiumId() != id) {
                var details = new StadiumDetails(rows.getString("title"), rows.getString("city"),
                        rows.getString("address"), rows.getObject("capacity", Integer.class));
                entry = new TournamentStadium(id, details, new ArrayList<>());
                stadiums.add(entry);
            }
            OffsetDateTime start = rows.getObject("start_time", OffsetDateTime.class);
            if (start != null) {
                OffsetDateTime end = rows.getObject("end_time", OffsetDateTime.class);
                entry.getWindows().add(new StadiumWindow(start.toInstant(), end.toInstant()));
            }
        }
        return List.copyOf(stadiums);
    }
}
