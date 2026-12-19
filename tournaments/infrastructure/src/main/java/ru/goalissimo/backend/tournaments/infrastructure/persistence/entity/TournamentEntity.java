package ru.goalissimo.backend.tournaments.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/**
 * Запись турнира в PostgreSQL.
 */
@Entity
@Table(name = "tournaments")
@Getter
public class TournamentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tournament_id")
    private Long id;

    @Column(name = "organizer_id", nullable = false)
    private Long organizerId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "tournament_type", nullable = false)
    private TournamentFormat format;

    @Column(name = "players_per_team", nullable = false)
    private int playersPerTeam;

    @Column(name = "planned_team_count", nullable = false)
    private int plannedTeamCount;

    @Column(name = "groups_per_tournament")
    private Integer groupCount;

    @Column(name = "roster_revision", insertable = false, updatable = false)
    private long rosterRevision;

    @Column(name = "start_date")
    private LocalDate startDate;

    /**
     * Создаёт пустую сущность для JPA.
     */
    protected TournamentEntity() {
        // Поля заполняет JPA при чтении записи.
    }

    /**
     * Создаёт запись по проверенным параметрам турнира.
     */
    public TournamentEntity(Tournament tournament) {
        this.organizerId = tournament.getOrganizerId();
        this.title = tournament.getTitle();
        this.description = tournament.getDescription();
        this.format = tournament.getFormat();
        this.playersPerTeam = tournament.getPlayersPerTeam();
        this.plannedTeamCount = tournament.getPlannedTeamCount();
        this.groupCount = tournament.getGroupCount();
        this.startDate = tournament.getStartDate();
    }

    /**
     * Возвращает параметры турнира для сценариев приложения.
     */
    public Tournament toModel() {
        return new Tournament(organizerId, title, description, playersPerTeam, plannedTeamCount,
                format, groupCount, startDate);
    }
}
