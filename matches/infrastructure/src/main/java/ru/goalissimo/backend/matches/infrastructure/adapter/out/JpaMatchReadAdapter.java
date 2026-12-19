package ru.goalissimo.backend.matches.infrastructure.adapter.out;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.query.EscapeCharacter;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.matches.application.dto.MatchDetails;
import ru.goalissimo.backend.matches.application.dto.MatchPage;
import ru.goalissimo.backend.matches.application.port.out.FindUpcomingMatchesOutPort;
import ru.goalissimo.backend.matches.application.port.out.ReadMatchCatalogOutPort;
import ru.goalissimo.backend.matches.domain.model.Match;
import ru.goalissimo.backend.matches.domain.model.MatchScore;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEntity;
import ru.goalissimo.backend.matches.infrastructure.persistence.repository.MatchRepository;

/**
 * Читает опубликованные матчи через Spring Data JPA.
 */
@Repository
@Transactional(readOnly = true)
public class JpaMatchReadAdapter implements FindUpcomingMatchesOutPort, ReadMatchCatalogOutPort {

    private final MatchRepository matches;

    /**
     * Создаёт адаптер чтения опубликованных матчей.
     *
     * @param matches репозиторий матчей
     */
    public JpaMatchReadAdapter(MatchRepository matches) {
        this.matches = matches;
    }

    /** {@inheritDoc} */
    @Override
    public MatchPage findStartingFrom(Instant from, String query, int page, int size) {
        var matchesPage = matches.findStartingFrom(
                from, titlePattern(query), PageRequest.of(page, size));
        return matchPage(matchesPage, false);
    }

    /** {@inheritDoc} */
    @Override
    public MatchPage findResults(Instant endedBy, String query, int page, int size) {
        var matchesPage = matches.findResults(
                endedBy, titlePattern(query), PageRequest.of(page, size));
        return matchPage(matchesPage, true);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<MatchDetails> findById(long matchId, Instant now) {
        return matches.findDetailsById(matchId)
                .map(entity -> match(entity, !entity.getEnd().isAfter(now)));
    }

    private static String titlePattern(String query) {
        return query.isEmpty() ? "" : "%" + EscapeCharacter.DEFAULT.escape(query) + "%";
    }

    private static MatchPage matchPage(Page<MatchEntity> entities, boolean includeScore) {
        var result = entities.map(entity -> match(entity, includeScore));
        return new MatchPage(
                result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages()
        );
    }

    private static MatchDetails match(MatchEntity entity, boolean includeScore) {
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
        var score = includeScore && entity.getResultConfirmedAt() != null
                ? new MatchScore(entity.getFirstTeamScore(), entity.getSecondTeamScore()) : null;
        return new MatchDetails(
                match, tournament.getTitle(), firstTeam.getTitle(),
                secondTeam.getTitle(), stadium.getTitle(), score
        );
    }
}
