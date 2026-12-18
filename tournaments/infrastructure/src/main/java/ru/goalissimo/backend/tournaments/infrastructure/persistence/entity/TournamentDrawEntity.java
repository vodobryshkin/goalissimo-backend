package ru.goalissimo.backend.tournaments.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import ru.goalissimo.backend.tournaments.application.dto.DrawPhase;

/**
 * Сохранённая жеребьёвка турнира.
 */
@Entity
@Table(name = "tournament_draws")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TournamentDrawEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "draw_id")
    private Long id;

    @Column(name = "tournament_id")
    private long tournamentId;

    @Column(name = "roster_revision")
    private long rosterRevision;

    @Enumerated(EnumType.STRING)
    @Column(name = "phase")
    private DrawPhase phase;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload")
    private String payload;
}
