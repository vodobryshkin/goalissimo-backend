package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;
import ru.goalissimo.backend.tournaments.application.exception.StadiumAccessException;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentStadiumsOutPort;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.StadiumRepository;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.StadiumWindowRow;

/**
 * Хранит общие реквизиты площадок и окна доступности каждого турнира в PostgreSQL.
 */
@Repository
public class JpaTournamentStadiumsAdapter implements TournamentStadiumsOutPort {

    private final StadiumRepository stadiums;

    /**
     * Создаёт адаптер.
     */
    public JpaTournamentStadiumsAdapter(StadiumRepository stadiums) {
        this.stadiums = stadiums;
    }

    @Override
    public long attach(long tournamentId, long organizerId, StadiumDetails details) {
        return stadiums.attach(tournamentId, organizerId, details.getTitle(), details.getCity(),
                details.getAddress(), details.getCapacity());
    }

    @Override
    public boolean isAttached(long tournamentId, long stadiumId) {
        return stadiums.isAttached(tournamentId, stadiumId);
    }

    @Override
    public List<TournamentStadium> findAll(long tournamentId) {
        return readStadiums(stadiums.findWindows(tournamentId, null));
    }

    @Override
    public Optional<TournamentStadium> find(long tournamentId, long stadiumId) {
        return readStadiums(stadiums.findWindows(tournamentId, stadiumId)).stream().findFirst();
    }

    @Override
    public void append(long tournamentId, long stadiumId, List<StadiumWindow> windows) {
        for (StadiumWindow window : windows) {
            stadiums.appendWindow(tournamentId, stadiumId, window.getStart(), window.getEnd());
        }
    }

    @Override
    public boolean updateDetails(long stadiumId, long organizerId, StadiumDetails details) {
        try {
            return stadiums.updateDetails(stadiumId, organizerId, details.getTitle(),
                    details.getCity(), details.getAddress(), details.getCapacity()) == 1;
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && "stadiums_identity".equals(violation.getConstraintName())) {
                throw new StadiumAccessException(
                        StadiumAccessException.Reason.STADIUM_IDENTITY_CONFLICT, exception);
            }
            throw exception;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeWindow(long tournamentId, long stadiumId, StadiumWindow window) {
        return stadiums.removeWindow(
                tournamentId, stadiumId, window.getStart(), window.getEnd()) == 1;
    }

    private static List<TournamentStadium> readStadiums(List<StadiumWindowRow> rows) {
        List<TournamentStadium> result = new ArrayList<>();
        TournamentStadium entry = null;
        for (var row : rows) {
            if (entry == null || entry.getStadiumId() != row.getStadiumId()) {
                var details = new StadiumDetails(row.getTitle(), row.getCity(),
                        row.getAddress(), row.getCapacity());
                entry = new TournamentStadium(row.getStadiumId(), details, new ArrayList<>());
                result.add(entry);
            }
            if (row.getStartTime() != null) {
                entry.getWindows().add(new StadiumWindow(row.getStartTime(), row.getEndTime()));
            }
        }
        return List.copyOf(result);
    }
}
