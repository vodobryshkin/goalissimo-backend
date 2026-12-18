package ru.goalissimo.backend.matches.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.StadiumEntity;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TeamEntity;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TournamentEntity;

/**
 * Запись опубликованного матча и ссылки на участников расписания.
 */
@Entity
@Table(name = "matches")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MatchEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "match_id")
    private Long id;

    // Участие команд и стадиона в турнире контролируют составные ключи Liquibase.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "tournament_id", nullable = false,
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT)
    )
    private TournamentEntity tournament;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "first_team_id", nullable = false,
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT)
    )
    private TeamEntity firstTeam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "second_team_id", nullable = false,
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT)
    )
    private TeamEntity secondTeam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "stadium_id", nullable = false,
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT)
    )
    private StadiumEntity stadium;

    @Column(name = "referee_id")
    private Integer refereeId;

    @Column(name = "start_time", nullable = false)
    private Instant start;

    @Column(name = "end_time", nullable = false)
    private Instant end;

    @Column(name = "first_team_score")
    private Integer firstTeamScore;

    @Column(name = "second_team_score")
    private Integer secondTeamScore;

    @Column(name = "result_confirmed_at")
    private Instant resultConfirmedAt;
}
