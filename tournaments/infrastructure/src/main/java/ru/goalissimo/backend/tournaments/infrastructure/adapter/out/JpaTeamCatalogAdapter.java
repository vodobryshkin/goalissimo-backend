package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.TeamPage;
import ru.goalissimo.backend.tournaments.application.dto.TeamSummary;
import ru.goalissimo.backend.tournaments.application.port.out.FindTeamsOutPort;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TeamRepository;

/** Читает каталог команд через Spring Data JPA. */
@Repository
public class JpaTeamCatalogAdapter implements FindTeamsOutPort {

    private static final Sort CATALOG_ORDER = Sort.by("title", "id");

    private final TeamRepository teams;

    /**
     * Создаёт адаптер чтения каталога.
     *
     * @param teams репозиторий команд
     */
    public JpaTeamCatalogAdapter(TeamRepository teams) {
        this.teams = teams;
    }

    /** {@inheritDoc} */
    @Override
    public TeamPage findByTitle(String title, int page, int size) {
        var pageable = PageRequest.of(page, size, CATALOG_ORDER);
        var entities = title.isEmpty()
                ? teams.findAll(pageable) : teams.findByTitleContainingIgnoreCase(title, pageable);
        var result = entities.map(team ->
                new TeamSummary(team.getId(), team.getTitle(), team.getLogoLink()));
        return new TeamPage(
                result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }
}
