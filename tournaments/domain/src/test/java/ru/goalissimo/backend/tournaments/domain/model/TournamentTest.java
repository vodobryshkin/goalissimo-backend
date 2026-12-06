package ru.goalissimo.backend.tournaments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentAlreadyStartedException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;

class TournamentTest {

    private static final long ORGANIZER_ID = 42L;
    private static final String TITLE = "Весенний турнир";
    private static final int PLAYERS_PER_TEAM = 7;
    private static final int PLANNED_TEAM_COUNT = 16;
    private static final LocalDate START_DATE = LocalDate.of(2027, 4, 10);

    @Test
    void creates_a_cup_with_group_stage_and_keeps_its_parameters() {
        String description = "Турнир для любительских команд";
        int groupCount = 4;

        var tournament = new Tournament(ORGANIZER_ID, TITLE, description, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, TournamentFormat.CUP_WITH_GROUP_STAGE, groupCount, START_DATE);

        assertThat(tournament).extracting(Tournament::getOrganizerId, Tournament::getTitle,
                Tournament::getDescription, Tournament::getPlayersPerTeam, Tournament::getPlannedTeamCount,
                Tournament::getFormat, Tournament::getGroupCount, Tournament::getStartDate)
                .containsExactly(ORGANIZER_ID, TITLE, description, PLAYERS_PER_TEAM, PLANNED_TEAM_COUNT,
                        TournamentFormat.CUP_WITH_GROUP_STAGE, groupCount, START_DATE);
    }

    @ParameterizedTest
    @EnumSource(value = TournamentFormat.class, names = {"CHAMPIONSHIP", "CUP"})
    void creates_a_tournament_without_groups_description_or_start_date(TournamentFormat format) {
        var tournament = new Tournament(ORGANIZER_ID, TITLE, null, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, format, null, null);

        assertThat(tournament).extracting(Tournament::getFormat, Tournament::getGroupCount,
                Tournament::getDescription, Tournament::getStartDate).containsExactly(format, null, null, null);
    }

    @ParameterizedTest
    @EnumSource(value = TournamentFormat.class, names = {"CHAMPIONSHIP", "CUP"})
    void rejects_groups_for_formats_without_group_stage(TournamentFormat format) {
        var failure = catchThrowable(() -> new Tournament(ORGANIZER_ID, TITLE, null, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, format, 4, null));

        assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("GROUP_COUNT_NOT_ALLOWED");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1})
    void rejects_missing_or_nonpositive_group_count_for_group_stage(Integer groupCount) {
        var failure = catchThrowable(() -> new Tournament(ORGANIZER_ID, TITLE, null, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, TournamentFormat.CUP_WITH_GROUP_STAGE, groupCount, null));

        assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("INVALID_GROUP_COUNT");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void rejects_missing_tournament_title(String title) {
        var failure = catchThrowable(() -> new Tournament(ORGANIZER_ID, title, null, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, TournamentFormat.CUP, null, null));

        assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("TOURNAMENT_TITLE_REQUIRED");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejects_nonpositive_players_per_team(int playersPerTeam) {
        var failure = catchThrowable(() -> new Tournament(ORGANIZER_ID, TITLE, null, playersPerTeam,
                PLANNED_TEAM_COUNT, TournamentFormat.CUP, null, null));

        assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("INVALID_PLAYERS_PER_TEAM");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1})
    void rejects_missing_or_nonpositive_planned_team_count(Integer plannedTeamCount) {
        var failure = catchThrowable(() -> new Tournament(ORGANIZER_ID, TITLE, null, PLAYERS_PER_TEAM,
                plannedTeamCount, TournamentFormat.CUP, null, null));

        assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("INVALID_PLANNED_TEAM_COUNT");
    }

    @Test
    void rejects_missing_tournament_format() {
        var failure = catchThrowable(() -> new Tournament(ORGANIZER_ID, TITLE, null, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, null, null, null));

        assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("TOURNAMENT_FORMAT_REQUIRED");
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L})
    void rejects_nonpositive_organizer_id(long organizerId) {
        var failure = catchThrowable(() -> new Tournament(organizerId, TITLE, null, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, TournamentFormat.CUP, null, null));

        assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("INVALID_ORGANIZER_ID");
    }

    @Test
    void considers_a_tournament_without_a_start_date_not_started() {
        var tournament = cup(null);

        boolean started = tournament.hasStartedBy(START_DATE);

        assertThat(started).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"2027-04-09, false", "2027-04-10, true", "2027-04-11, true"})
    void checks_whether_a_tournament_has_started_on_a_date(LocalDate date, boolean expected) {
        var tournament = cup(START_DATE);

        boolean started = tournament.hasStartedBy(date);

        assertThat(started).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "2027-04-11")
    void allows_the_tournament_organizer_to_change_participants_before_the_start(LocalDate startDate) {
        var tournament = cup(startDate);

        var failure = catchThrowable(() -> tournament.checkParticipantChangeAllowed(ORGANIZER_ID, START_DATE));

        assertThat(failure).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-04-10", "2027-04-11"})
    void prevents_changing_participants_on_or_after_the_start_date(LocalDate date) {
        var tournament = cup(START_DATE);

        var failure = catchThrowable(() -> tournament.checkParticipantChangeAllowed(ORGANIZER_ID, date));

        assertThat(failure).isExactlyInstanceOf(TournamentAlreadyStartedException.class)
                .hasMessage("TOURNAMENT_ALREADY_STARTED");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "2027-04-09")
    void prevents_another_organizer_from_changing_participants_regardless_of_the_start_date(LocalDate startDate) {
        var tournament = cup(startDate);
        long anotherOrganizer = ORGANIZER_ID + 1;

        var failure = catchThrowable(() -> tournament.checkParticipantChangeAllowed(anotherOrganizer, START_DATE));

        assertThat(failure).isExactlyInstanceOf(TournamentOrganizerMismatchException.class)
                .hasMessage("TOURNAMENT_ORGANIZER_MISMATCH");
    }

    private static Tournament cup(LocalDate startDate) {
        return new Tournament(ORGANIZER_ID, TITLE, null, PLAYERS_PER_TEAM,
                PLANNED_TEAM_COUNT, TournamentFormat.CUP, null, startDate);
    }
}
