package ru.goalissimo.backend.matches.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.goalissimo.backend.matches.domain.model.MatchEventType;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.PlayerEntity;

/**
 * Запись события матча в PostgreSQL.
 */
@Entity
@Table(name = "match_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MatchEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "match_event_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private MatchEntity match;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id")
    private PlayerEntity player;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private MatchEventType type;

    @Column(name = "description", nullable = false)
    private String description;

    /** Создаёт событие опубликованного матча. */
    public static MatchEventEntity create(
            MatchEntity match, PlayerEntity player, MatchEventType type, String description
    ) {
        var event = new MatchEventEntity();
        event.match = match;
        event.update(player, type, description);
        return event;
    }

    /** Применяет изменения к записи. */
    public void update(PlayerEntity player, MatchEventType type, String description) {
        this.player = player;
        this.type = type;
        this.description = description;
    }
}
