package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.sql.Types;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.CreateTeamCommand;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.port.out.TeamSetupOutPort;

/**
 * Создаёт команды и подтверждает связи тренеров в PostgreSQL.
 */
@Repository
public class TeamSetupJdbcAdapter implements TeamSetupOutPort {

    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер подготовки команд.
     *
     * @param jdbc клиент SQL-запросов
     */
    public TeamSetupJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TeamDetails create(CreateTeamCommand command) {
        long teamId = jdbc.sql(
                """
                INSERT INTO teams (title, description, logo_link)
                VALUES (:title, :description, :logoLink)
                RETURNING team_id
                """).param("title", command.getTitle())
                .param("description", command.getDescription(), Types.VARCHAR)
                .param("logoLink", command.getLogoLink(), Types.VARCHAR)
                .query(Long.class).single();
        return new TeamDetails(
                teamId, command.getTitle(), command.getDescription(), command.getLogoLink());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean teamExists(long teamId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM teams WHERE team_id = :team)")
                .param("team", teamId).query(Boolean.class).single();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Long> findCoachId(long userId) {
        return jdbc.sql("SELECT coach_id FROM coaches WHERE user_id = :user")
                .param("user", userId).query(Long.class).optional();
    }

    /**
     * Сохраняет связь и закрывает совпадающий запрос одним атомарным SQL-запросом.
     *
     * @param teamId идентификатор команды
     * @param coachId идентификатор профиля тренера
     */
    @Override
    public void confirmCoach(long teamId, long coachId) {
        jdbc.sql(
                """
                WITH confirmation AS (
                    INSERT INTO teams_coaches (team_id, coach_id) VALUES (:team, :coach)
                    ON CONFLICT (coach_id, team_id) DO NOTHING
                )
                DELETE FROM coach_team_requests WHERE coach_id = :coach AND team_id = :team
                """).param("team", teamId).param("coach", coachId).update();
    }
}
