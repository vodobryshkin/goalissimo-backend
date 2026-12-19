package ru.goalissimo.backend.users.application.dto;

import lombok.Data;

/** Краткие сведения об игроке для каталога. */
@Data
public final class PlayerSummary {

    /** Идентификатор профиля игрока из players.player_id. */
    private final long playerId;

    /** Полное имя игрока или логин, если имя не задано. */
    private final String displayName;

    /** Ссылка на аватар или null. */
    private final String avatarLink;
}
