package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.Optional;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SaveTournamentOutPort;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TournamentEntity;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TournamentRepository;

/**
 * Выполняет операции создания турнира через Spring Data JPA.
 */
@Repository
public class JpaTournamentAdapter implements FindOrganizerOutPort, SaveTournamentOutPort {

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
}
