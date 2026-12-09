package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.sql.Types;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SaveTournamentOutPort;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;

/**
 * Выполняет операции создания турнира в PostgreSQL.
 */
@Repository
public class TournamentJdbcAdapter implements FindOrganizerOutPort, SaveTournamentOutPort {

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер доступа к PostgreSQL.
     *
     * @param jdbc клиент SQL-запросов
     */
    public TournamentJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Long> findIdByUserId(long userId) {
        return jdbc.sql("SELECT organizer_id FROM organizers WHERE user_id = :userId")
                .param("userId", userId).query(Long.class).optional();
    }

    /**
     * Сохраняет параметры и связь с организатором одним SQL-запросом.
     *
     * @param tournament проверенные данные нового турнира
     * @return идентификатор, назначенный PostgreSQL
     */
    @Override
    public long save(Tournament tournament) {
        return jdbc.sql(
                """
                INSERT INTO tournaments (organizer_id, title, description, tournament_type,
                                         players_per_team, planned_team_count, groups_per_tournament, start_date)
                VALUES (:organizerId, :title, :description, :format,
                        :playersPerTeam, :plannedTeamCount, :groupCount, :startDate)
                RETURNING tournament_id
                """)
                .param("organizerId", tournament.getOrganizerId())
                .param("title", tournament.getTitle())
                .param("description", tournament.getDescription(), Types.VARCHAR)
                .param("format", tournament.getFormat().name())
                .param("playersPerTeam", tournament.getPlayersPerTeam())
                .param("plannedTeamCount", tournament.getPlannedTeamCount())
                .param("groupCount", tournament.getGroupCount(), Types.INTEGER)
                .param("startDate", tournament.getStartDate(), Types.DATE)
                .query(Long.class).single();
    }
}
