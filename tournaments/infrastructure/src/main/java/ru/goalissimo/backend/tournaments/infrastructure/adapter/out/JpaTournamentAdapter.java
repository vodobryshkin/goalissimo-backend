package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.MyTournamentPage;
import ru.goalissimo.backend.tournaments.application.dto.MyTournamentSummary;
import ru.goalissimo.backend.tournaments.application.dto.TournamentPage;
import ru.goalissimo.backend.tournaments.application.dto.TournamentSummary;
import ru.goalissimo.backend.tournaments.application.port.out.FindMyTournamentsOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindTournamentsOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SaveTournamentOutPort;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TournamentEntity;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TournamentRepository;

/**
 * Читает и сохраняет турниры через Spring Data JPA.
 */
@Repository
public class JpaTournamentAdapter
        implements FindOrganizerOutPort, SaveTournamentOutPort, FindMyTournamentsOutPort,
        FindTournamentsOutPort {

    private final TournamentRepository tournaments;

    /**
     * Создаёт адаптер хранения турниров.
     */
    public JpaTournamentAdapter(TournamentRepository tournaments) {
        this.tournaments = tournaments;
    }

    @Override
    public Optional<Long> findIdByUserId(long userId) {
        return tournaments.findOrganizerId(userId);
    }

    @Override
    public long save(Tournament tournament) {
        return tournaments.save(new TournamentEntity(tournament)).getId();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TournamentPage findAll(int page, int size) {
        var result = tournaments.findCatalog(PageRequest.of(page, size)).map(tournament ->
                new TournamentSummary(tournament.getId(), tournament.getTitle(),
                        tournament.getDescription(), tournament.getFormat(),
                        tournament.getPlayersPerTeam(), tournament.getPlannedTeamCount(),
                        tournament.getStartDate()));
        return new TournamentPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public MyTournamentPage findByUserId(long userId, int page, int size) {
        var result = tournaments.findMine(userId, PageRequest.of(page, size)).map(tournament ->
                new MyTournamentSummary(
                        tournament.getId(), tournament.getTitle(),
                        tournament.getFormat(), tournament.getStartDate()));
        return new MyTournamentPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }
}
