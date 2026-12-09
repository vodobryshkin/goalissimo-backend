package ru.goalissimo.backend.tournaments.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.goalissimo.backend.tournaments.domain.exception.DrawRulesException;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class DrawAlgorithmTest {

    private final RandomGenerator random = RandomGeneratorFactory.getDefault().create(37L);
    private final DrawAlgorithm algorithm = new DrawAlgorithm(random);

    @Test
    void championship_seeds_every_team_once() {
        var tournament = tournament(TournamentFormat.CHAMPIONSHIP, null);
        var teams = teams(4);

        var draw = algorithm.draw(tournament, teams, List.of());

        assertThat(draw.getSeedOrder()).containsExactlyInAnyOrderElementsOf(teams);
        assertThat(draw.getCupSlots()).isEmpty();
        assertThat(draw.getGroups()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"2,1,0", "4,2,0", "5,4,3", "6,4,2", "8,4,0"})
    void cup_uses_the_next_power_of_two_and_represents_byes_as_single_team_slots(
            int teamCount, int slots, int byes
    ) {
        var tournament = tournament(TournamentFormat.CUP, null);
        var teams = teams(teamCount);

        var pairs = algorithm.draw(tournament, teams, List.of()).getCupSlots();

        assertThat(pairs).hasSize(slots).allSatisfy(pair -> assertThat(pair.size()).isBetween(1, 2));
        assertThat(pairs.stream().filter(pair -> pair.size() == 1)).hasSize(byes);
        assertThat(pairs).flatExtracting(pair -> pair).containsExactlyInAnyOrderElementsOf(teams);
    }

    @Test
    void unseeded_groups_are_balanced_and_cover_the_roster_without_duplicates() {
        var tournament = tournament(TournamentFormat.CUP_WITH_GROUP_STAGE, 3);
        var teams = teams(7);

        var groups = algorithm.draw(tournament, teams, List.of()).getGroups();

        assertThat(groups).extracting(List::size).containsExactly(3, 2, 2);
        assertThat(groups).flatExtracting(group -> group).containsExactlyInAnyOrderElementsOf(teams);
    }

    @Test
    void prepares_rating_pots_with_team_id_as_the_tiebreak() {
        var tournament = tournament(TournamentFormat.CUP_WITH_GROUP_STAGE, 3);
        var teams = List.of(7L, 4L, 1L, 5L, 2L, 6L, 3L);
        var ratings = Map.of(7L, 0, 4L, 80, 1L, 100, 5L, 50, 2L, 100, 6L, 40, 3L, 95);

        var pots = algorithm.preparePots(tournament, teams, ratings);

        assertThat(pots).containsExactly(List.of(1L, 2L, 3L), List.of(4L, 5L, 6L), List.of(7L));
    }

    @Test
    void places_each_pot_in_distinct_groups_and_balances_the_incomplete_pot() {
        var tournament = tournament(TournamentFormat.CUP_WITH_GROUP_STAGE, 3);
        var pots = List.of(List.of(1L, 2L, 3L), List.of(4L, 5L, 6L), List.of(7L, 8L));

        var groups = algorithm.draw(tournament, teams(8), pots).getGroups();

        assertThat(groups).extracting(List::size).containsExactly(3, 3, 2);
        assertThat(groups).flatExtracting(group -> group).containsExactlyInAnyOrderElementsOf(teams(8));
        assertThat(groups).allSatisfy(group -> assertThat(group.stream().filter(pots.getFirst()::contains))
                .hasSize(1));
        assertThat(groups).allSatisfy(group -> assertThat(group.stream().filter(pots.get(1)::contains))
                .hasSize(1));
    }

    @Test
    void requires_at_least_two_teams_per_group() {
        var tournament = tournament(TournamentFormat.CUP_WITH_GROUP_STAGE, 3);

        assertThatThrownBy(() -> algorithm.draw(tournament, teams(5), List.of()))
                .isInstanceOf(DrawRulesException.class).hasMessage("DRAW_INSUFFICIENT_TEAMS");
    }

    @Test
    void requires_at_least_two_teams_for_a_cup() {
        var tournament = tournament(TournamentFormat.CUP, null);

        assertThatThrownBy(() -> algorithm.draw(tournament, teams(1), List.of()))
                .isInstanceOf(DrawRulesException.class).hasMessage("DRAW_INSUFFICIENT_TEAMS");
    }

    @Test
    void requires_ratings_for_exactly_the_participating_teams() {
        var tournament = tournament(TournamentFormat.CUP_WITH_GROUP_STAGE, 1);

        assertThatThrownBy(() -> algorithm.preparePots(tournament, teams(2), Map.of(1L, 10, 3L, 20)))
                .isInstanceOf(DrawRulesException.class).hasMessage("DRAW_INVALID_RATINGS");
    }

    @Test
    void rejects_rating_pots_for_a_championship() {
        var tournament = tournament(TournamentFormat.CHAMPIONSHIP, null);

        assertThatThrownBy(() -> algorithm.preparePots(tournament, teams(2), Map.of(1L, 10, 2L, 20)))
                .isInstanceOf(DrawRulesException.class).hasMessage("DRAW_POTS_UNSUPPORTED");
    }

    private static List<Long> teams(int count) {
        return LongStream.rangeClosed(1, count).boxed().toList();
    }

    private static Tournament tournament(TournamentFormat format, Integer groupCount) {
        return new Tournament(1, "Турнир", null, 7, 16, format, groupCount, null);
    }
}
