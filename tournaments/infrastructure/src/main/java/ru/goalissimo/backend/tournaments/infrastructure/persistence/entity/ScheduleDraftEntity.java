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
 * Черновик расписания турнира.
 */
@Entity
@Table(name = "tournament_schedule_drafts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ScheduleDraftEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "draft_id")
    private Long id;

    @Column(name = "tournament_id")
    private long tournamentId;

    /**
     * Создаёт черновик для турнира.
     */
    public static ScheduleDraftEntity forTournament(long tournamentId) {
        var draft = new ScheduleDraftEntity();
        draft.tournamentId = tournamentId;
        return draft;
    }
}
