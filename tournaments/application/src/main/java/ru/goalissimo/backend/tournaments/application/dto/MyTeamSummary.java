package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;

/** Краткая карточка команды, с которой связан текущий пользователь. */
@Data
public final class MyTeamSummary {

    /** Идентификатор команды. */
    private final long id;

    /** Название команды. */
    private final String title;

    /** Ссылка на логотип или null. */
    private final String logoLink;

    /** Роли пользователя в команде. Возможные значения ROLE_PLAYER и ROLE_COACH. */
    private final List<MembershipRole> roles;

    /** Роль пользователя в конкретной команде. */
    public enum MembershipRole {
        ROLE_PLAYER,
        ROLE_COACH
    }
}
