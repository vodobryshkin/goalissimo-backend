package ru.goalissimo.backend.tournaments.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;
import ru.goalissimo.backend.tournaments.domain.model.MatchPair;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.domain.model.ScheduleVenue;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

class SchedulePlannerTest {

    private static final Instant EIGHT = Instant.parse("2030-08-10T08:00:00Z");
    private static final Instant NINE = EIGHT.plusSeconds(3600);
    private static final Instant TEN = NINE.plusSeconds(3600);
    private static final MatchPair FIRST = new MatchPair(1, 2);
    private static final MatchPair SECOND = new MatchPair(3, 4);
    private static final ScheduleVenue VENUE = new ScheduleVenue(9, List.of(new StadiumWindow(EIGHT, TEN)));

    private final SchedulePlanner planner = new SchedulePlanner();

    @Test
    void schedules_every_championship_pair_once() {
        var draw = new DrawLayout(TournamentFormat.CHAMPIONSHIP, List.of(1L, 2L, 3L, 4L), List.of(), List.of());

        var pairs = SchedulePlanner.fixtures(draw);

        assertThat(pairs).extracting(MatchPair::getFirstTeamId, MatchPair::getSecondTeamId)
                .containsExactly(tuple(1L, 2L), tuple(1L, 3L), tuple(1L, 4L),
                        tuple(2L, 3L), tuple(2L, 4L), tuple(3L, 4L));
    }

    @Test
    void schedules_only_pairs_within_each_group() {
        var draw = new DrawLayout(TournamentFormat.CUP_WITH_GROUP_STAGE, List.of(), List.of(),
                List.of(List.of(1L, 2L, 3L), List.of(4L, 5L)));

        var pairs = SchedulePlanner.fixtures(draw);

        assertThat(pairs).extracting(MatchPair::getFirstTeamId, MatchPair::getSecondTeamId)
                .containsExactly(tuple(1L, 2L), tuple(1L, 3L), tuple(2L, 3L), tuple(4L, 5L));
    }

    @Test
    void schedules_only_cup_slots_with_two_known_teams() {
        var draw = new DrawLayout(TournamentFormat.CUP, List.of(), List.of(List.of(1L), List.of(2L, 3L)), List.of());

        var pairs = SchedulePlanner.fixtures(draw);

        assertThat(pairs).extracting(MatchPair::getFirstTeamId, MatchPair::getSecondTeamId)
                .containsExactly(tuple(2L, 3L));
    }

    @Test
    void accepts_a_match_starting_when_the_same_stadium_becomes_free() {
        var booked = new MatchPlacement(SECOND, 9, EIGHT, NINE);

        var matches = planner.plan(List.of(FIRST), List.of(VENUE), List.of(booked), 60);

        assertThat(matches).extracting(MatchPlacement::getStart, MatchPlacement::getEnd)
                .containsExactly(tuple(NINE, TEN));
    }

    @Test
    void accepts_a_match_starting_when_the_same_team_becomes_free_at_another_venue() {
        var booked = new MatchPlacement(new MatchPair(7, 1), 12, EIGHT, NINE);

        var matches = planner.plan(List.of(FIRST), List.of(VENUE), List.of(booked), 60);

        assertThat(matches).extracting(MatchPlacement::getStart, MatchPlacement::getStadiumId)
                .containsExactly(tuple(NINE, 9L));
    }

    @Test
    void allows_simultaneous_matches_at_different_venues_for_disjoint_teams() {
        var stadiums = List.of(new ScheduleVenue(9, List.of(new StadiumWindow(EIGHT, NINE))),
                new ScheduleVenue(12, List.of(new StadiumWindow(EIGHT, NINE))));

        var matches = planner.plan(List.of(FIRST, SECOND), stadiums, List.of(), 60);

        assertThat(matches).extracting(MatchPlacement::getStart, MatchPlacement::getStadiumId)
                .containsExactly(tuple(EIGHT, 9L), tuple(EIGHT, 12L));
    }

    @Test
    void backtracks_when_a_later_pair_can_only_play_in_the_first_slot() {
        var booked = new MatchPlacement(new MatchPair(7, 3), 15, NINE, TEN);

        var matches = planner.plan(List.of(FIRST, SECOND), List.of(VENUE), List.of(booked), 60);

        assertThat(matches).extracting(MatchPlacement::getPair, MatchPlacement::getStart)
                .containsExactly(tuple(SECOND, EIGHT), tuple(FIRST, NINE));
    }

    @Test
    void reports_a_conflict_when_no_single_window_contains_the_whole_match() {
        var venue = new ScheduleVenue(9, List.of(new StadiumWindow(EIGHT, NINE), new StadiumWindow(NINE, TEN)));

        assertThatThrownBy(() -> planner.plan(List.of(FIRST), List.of(venue), List.of(), 90))
                .isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_CONFLICT");
    }

    @Test
    void distinguishes_search_limit_from_proven_conflict() {
        var bounded = new SchedulePlanner(1);

        assertThatThrownBy(() -> bounded.plan(List.of(FIRST, SECOND), List.of(VENUE), List.of(), 60))
                .isInstanceOf(ScheduleRulesException.class).hasMessage("SCHEDULE_SEARCH_LIMIT");
    }

    @Test
    void rejects_non_positive_match_duration() {
        assertThatThrownBy(() -> planner.plan(List.of(FIRST), List.of(VENUE), List.of(), 0))
                .isInstanceOf(ScheduleRulesException.class).hasMessage("INVALID_MATCH_DURATION");
    }
}
