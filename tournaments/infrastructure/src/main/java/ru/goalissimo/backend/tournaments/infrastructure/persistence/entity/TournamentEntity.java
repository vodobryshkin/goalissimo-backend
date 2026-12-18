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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/**
 * Запись турнира в PostgreSQL.
 */
@Entity
@Table(name = "tournaments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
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

    @Column(name = "start_date")
    private LocalDate startDate;
}
