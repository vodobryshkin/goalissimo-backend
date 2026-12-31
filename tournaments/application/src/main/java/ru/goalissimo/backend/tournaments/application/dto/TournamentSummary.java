package ru.goalissimo.backend.tournaments.application.dto;

import java.time.LocalDate;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/** Сведения о турнире для карточки в каталоге. */
@Data
public final class TournamentSummary {

    /** Идентификатор турнира. */
    private final long id;

    /** Название турнира. */
    private final String title;

    /** Описание турнира или null. */
    private final String description;

    /** Формат проведения турнира. */
    private final TournamentFormat format;

    /** Количество игроков одной команды в матче. */
    private final int playersPerTeam;

    /** Плановое количество команд. */
    private final int plannedTeamCount;

    /** Плановая дата начала или null, если её ещё не назначили. */
    private final LocalDate startDate;
}
