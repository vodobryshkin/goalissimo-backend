package ru.goalissimo.backend.tournaments.infrastructure.config;

import java.util.List;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentStadiumCommand;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;
import ru.goalissimo.backend.tournaments.application.port.in.FindTournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.application.usecase.TournamentStadiumsUseCase;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

/**
 * Сохраняет привязку стадиона и его начальные окна в одной транзакции с откатом при ошибке.
 */
@Transactional(isolation = Isolation.READ_COMMITTED)
public class TransactionalTournamentStadiums
        implements TournamentStadiumsInPort, FindTournamentStadiumsInPort {

    private final TournamentStadiumsUseCase stadiums;

    /**
     * Создаёт транзакционные порты стадионов турнира.
     *
     * @param stadiums прикладные сценарии работы со стадионами
     */
    public TransactionalTournamentStadiums(TournamentStadiumsUseCase stadiums) {
        this.stadiums = stadiums;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentStadium create(
            long userId, long tournamentId, CreateTournamentStadiumCommand command
    ) {
        return stadiums.create(userId, tournamentId, command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public List<TournamentStadium> list(long userId, long tournamentId) {
        return stadiums.list(userId, tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentStadium addWindow(
            long userId, long tournamentId, long stadiumId, StadiumWindow window
    ) {
        return stadiums.addWindow(userId, tournamentId, stadiumId, window);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentStadium update(
            long userId, long tournamentId, long stadiumId, StadiumDetails details
    ) {
        return stadiums.update(userId, tournamentId, stadiumId, details);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public List<TournamentStadium> findForScheduling(long tournamentId) {
        return stadiums.findForScheduling(tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentStadium changeWindow(
            long userId, long tournamentId, long stadiumId,
            StadiumWindow original, StadiumWindow replacement
    ) {
        return stadiums.changeWindow(userId, tournamentId, stadiumId, original, replacement);
    }
}
