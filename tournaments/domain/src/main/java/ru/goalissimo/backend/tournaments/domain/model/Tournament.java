package ru.goalissimo.backend.tournaments.domain.model;

import java.time.LocalDate;
import lombok.Getter;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentAlreadyStartedException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;

/**
 * Футбольный турнир с параметрами проведения и организатором.
 */
@Getter
public final class Tournament {

    private final long organizerId;
    private final String title;
    private final String description;
    private final int playersPerTeam;
    private final int plannedTeamCount;
    private final TournamentFormat format;
    private final Integer groupCount;
    private final LocalDate startDate;

    /**
     * Создаёт турнир с заданным форматом и параметрами проведения.
     *
     * @param organizerId идентификатор профиля организатора
     * @param title название турнира
     * @param description описание турнира или null
     * @param playersPerTeam число игроков одной команды в матче
     * @param plannedTeamCount плановое число команд
     * @param format формат проведения турнира
     * @param groupCount число групп для кубка с групповым этапом, иначе null
     * @param startDate дата начала турнира или null, если дата ещё не назначена
     * @throws IllegalArgumentException если нарушены требования к параметрам турнира
     */
    public Tournament(
            long organizerId,
            String title,
            String description,
            int playersPerTeam,
            Integer plannedTeamCount,
            TournamentFormat format,
            Integer groupCount,
            LocalDate startDate
    ) {
        if (organizerId <= 0) {
            throw new IllegalArgumentException("INVALID_ORGANIZER_ID");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("TOURNAMENT_TITLE_REQUIRED");
        }
        if (playersPerTeam <= 0) {
            throw new IllegalArgumentException("INVALID_PLAYERS_PER_TEAM");
        }
        if (plannedTeamCount == null || plannedTeamCount <= 0) {
            throw new IllegalArgumentException("INVALID_PLANNED_TEAM_COUNT");
        }
        if (format == null) {
            throw new IllegalArgumentException("TOURNAMENT_FORMAT_REQUIRED");
        }
        validateGroupCount(format, groupCount);

        this.organizerId = organizerId;
        this.title = title;
        this.description = description;
        this.playersPerTeam = playersPerTeam;
        this.plannedTeamCount = plannedTeamCount;
        this.format = format;
        this.groupCount = groupCount;
        this.startDate = startDate;
    }

    /**
     * Проверяет, начался ли турнир к указанной дате включительно.
     *
     * @param date дата, на которую проверяется состояние турнира
     * @return true, если назначенная дата начала наступила. Без даты начала возвращает false.
     */
    public boolean hasStartedBy(LocalDate date) {
        return startDate != null && !startDate.isAfter(date);
    }

    /**
     * Проверяет, что указанный профиль принадлежит организатору турнира.
     *
     * @param organizerId идентификатор профиля организатора
     * @throws TournamentOrganizerMismatchException если профиль не относится к организатору турнира
     */
    public void checkOrganizer(long organizerId) {
        if (this.organizerId != organizerId) {
            throw new TournamentOrganizerMismatchException();
        }
    }

    /**
     * Проверяет право организатора изменить состав участников до начала турнира.
     *
     * @param organizerId идентификатор профиля организатора, меняющего состав
     * @param date дата изменения состава
     * @throws TournamentOrganizerMismatchException если профиль не связан с турниром
     * @throws TournamentAlreadyStartedException если дата начала наступила
     */
    public void checkParticipantChangeAllowed(long organizerId, LocalDate date) {
        checkOrganizer(organizerId);
        if (hasStartedBy(date)) {
            throw new TournamentAlreadyStartedException();
        }
    }

    private static void validateGroupCount(TournamentFormat format, Integer groupCount) {
        if (format == TournamentFormat.CUP_WITH_GROUP_STAGE) {
            if (groupCount == null || groupCount <= 0) {
                throw new IllegalArgumentException("INVALID_GROUP_COUNT");
            }
        } else if (groupCount != null) {
            throw new IllegalArgumentException("GROUP_COUNT_NOT_ALLOWED");
        }
    }
}
