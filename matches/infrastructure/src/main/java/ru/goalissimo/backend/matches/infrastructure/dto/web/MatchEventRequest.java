package ru.goalissimo.backend.matches.infrastructure.dto.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.Positive;
import lombok.Setter;
import ru.goalissimo.backend.matches.application.dto.MatchEventChanges;
import ru.goalissimo.backend.matches.domain.model.MatchEventType;

/** Данные для создания или частичного изменения события. */
public class MatchEventRequest {

    /** Игрок из подтверждённого состава одной из команд матча. */
    @Positive
    private Long playerId;

    /** Тип события. */
    @Setter
    @JsonSetter(nulls = Nulls.FAIL)
    private MatchEventType type;

    /** Непустое текстовое описание события. */
    @Setter
    @JsonSetter(nulls = Nulls.FAIL)
    private String description;

    @JsonIgnore
    private boolean playerSpecified;

    /** Принимает идентификатор игрока или null для снятия привязки. */
    public void setPlayerId(Long playerId) {
        this.playerId = playerId;
        this.playerSpecified = true;
    }

    /** Возвращает данные с признаком присутствия поля игрока. */
    public MatchEventChanges changes() {
        return new MatchEventChanges(playerId, playerSpecified, type, description);
    }
}
