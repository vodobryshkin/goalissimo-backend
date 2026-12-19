package ru.goalissimo.backend.tournaments.application.dto;

import java.time.LocalDate;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/** Краткая карточка турнира, с которым связан текущий пользователь. */
@Data
public final class MyTournamentSummary {

    /** Идентификатор турнира. */
    private final long id;

    /** Название турнира. */
    private final String title;

    /** Формат турнира. */
    private final TournamentFormat format;

    /** Плановая дата начала или null, если её ещё не назначили. */
    private final LocalDate startDate;
}
