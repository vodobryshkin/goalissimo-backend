package ru.goalissimo.backend.matches.infrastructure.adapter.out;

import java.time.Instant;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.matches.application.dto.UpcomingMatch;
import ru.goalissimo.backend.matches.application.dto.UpcomingMatchPage;
import ru.goalissimo.backend.matches.application.port.out.FindUpcomingMatchesOutPort;
import ru.goalissimo.backend.matches.domain.model.Match;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEntity;
import ru.goalissimo.backend.matches.infrastructure.persistence.repository.MatchRepository;

/**
 * Читает опубликованные матчи через Spring Data JPA.
 */
@Repository
public class JpaUpcomingMatchesAdapter implements FindUpcomingMatchesOutPort {

    private final MatchRepository matches;

    /**
     * Создаёт адаптер чтения опубликованных матчей.
     *
     * @param matches репозиторий матчей
     */
    public JpaUpcomingMatchesAdapter(MatchRepository matches) {
        this.matches = matches;
    }

    /** {@inheritDoc} */
    @Override
    public UpcomingMatchPage findStartingFrom(Instant from, String query, int page, int size) {
        String titlePattern = query.isEmpty() ? "" : "%" + query + "%";
        var result = matches.findStartingFrom(from, titlePattern, PageRequest.of(page, size))
                .map(JpaUpcomingMatchesAdapter::match);
        return new UpcomingMatchPage(
                result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages()
        );
    }

    private static UpcomingMatch match(MatchEntity entity) {
        var tournament = entity.getTournament();
        var firstTeam = entity.getFirstTeam();
        var secondTeam = entity.getSecondTeam();
        var stadium = entity.getStadium();
        Integer refereeId = entity.getRefereeId();
        var match = new Match(
                entity.getId(), tournament.getId(), firstTeam.getId(), secondTeam.getId(),
                stadium.getId(), refereeId == null ? null : refereeId.longValue(),
                entity.getStart(), entity.getEnd()
        );
        return new UpcomingMatch(
                match, tournament.getTitle(), firstTeam.getTitle(),
                secondTeam.getTitle(), stadium.getTitle()
        );
    }
}
