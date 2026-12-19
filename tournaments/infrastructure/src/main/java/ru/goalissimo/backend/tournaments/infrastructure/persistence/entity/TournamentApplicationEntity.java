package ru.goalissimo.backend.tournaments.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Запись заявки команды на участие в турнире.
 */
@Entity
@Table(name = "tournament_team_applications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TournamentApplicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "application_id")
    private Long id;

    @Column(name = "tournament_id")
    private long tournamentId;

    @Column(name = "team_id")
    private long teamId;
}
