package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

/** Строка выборки команд текущего пользователя. */
public interface TeamMembershipRow {

    /** Возвращает идентификатор команды. */
    long getId();

    /** Возвращает название команды. */
    String getTitle();

    /** Возвращает ссылку на логотип или null. */
    String getLogoLink();

    /** Проверяет наличие игрока в текущем составе команды. */
    boolean getPlayer();

    /** Проверяет подтверждённую связь тренера с командой. */
    boolean getCoach();
}
