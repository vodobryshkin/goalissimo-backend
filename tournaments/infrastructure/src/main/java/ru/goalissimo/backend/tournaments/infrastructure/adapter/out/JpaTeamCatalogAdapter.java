package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.EnumSet;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.MyTeamSummary;
import ru.goalissimo.backend.tournaments.application.dto.MyTeamSummary.MembershipRole;
import ru.goalissimo.backend.tournaments.application.dto.TeamPage;
import ru.goalissimo.backend.tournaments.application.dto.TeamSummary;
import ru.goalissimo.backend.tournaments.application.port.out.FindTeamsOutPort;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TeamMembershipRow;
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

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public List<MyTeamSummary> findByUserId(long userId) {
        return teams.findMemberships(userId).stream().map(JpaTeamCatalogAdapter::summary).toList();
    }

    private static MyTeamSummary summary(TeamMembershipRow row) {
        var roles = EnumSet.noneOf(MembershipRole.class);
        if (row.getPlayer()) {
            roles.add(MembershipRole.ROLE_PLAYER);
        }
        if (row.getCoach()) {
            roles.add(MembershipRole.ROLE_COACH);
        }
        return new MyTeamSummary(
                row.getId(), row.getTitle(), row.getLogoLink(), List.copyOf(roles));
    }
}
