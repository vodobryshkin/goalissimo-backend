package ru.goalissimo.backend.tournaments.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;

/**
 * Матч черновика расписания до публикации.
 */
@Entity
@Table(name = "tournament_schedule_draft_matches")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DraftMatchEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "match_id")
    private Long id;

    @Column(name = "draft_id")
    private long draftId;

    @Column(name = "tournament_id")
    private long tournamentId;

    @Column(name = "first_team_id")
    private long firstTeamId;

    @Column(name = "second_team_id")
    private long secondTeamId;

    @Column(name = "stadium_id")
    private long stadiumId;

    @Column(name = "start_time")
    private Instant start;

    @Column(name = "end_time")
    private Instant end;

    /**
     * Создаёт запись размещения матча в черновике.
     */
    public static DraftMatchEntity forPlacement(
            long draftId, long tournamentId, MatchPlacement placement
    ) {
        var match = new DraftMatchEntity();
        match.draftId = draftId;
        match.tournamentId = tournamentId;
        match.firstTeamId = placement.getPair().getFirstTeamId();
        match.secondTeamId = placement.getPair().getSecondTeamId();
        match.stadiumId = placement.getStadiumId();
        match.start = placement.getStart();
        match.end = placement.getEnd();
        return match;
    }
}
