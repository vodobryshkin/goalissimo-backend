package ru.goalissimo.backend.tournaments.infrastructure.config;

import java.util.Map;
import java.util.Optional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;
import ru.goalissimo.backend.tournaments.application.port.in.FindConfirmedTournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.usecase.TournamentDrawUseCase;

/**
 * Выполняет проверки и изменения жеребьёвки под одной блокировкой турнира.
 */
@Transactional(isolation = Isolation.READ_COMMITTED)
public class TransactionalTournamentDraw
        implements TournamentDrawInPort, FindConfirmedTournamentDrawInPort {

    private final TournamentDrawUseCase draws;

    /**
     * Создаёт транзакционные порты жеребьёвки.
     *
     * @param draws прикладные сценарии жеребьёвки
     */
    public TransactionalTournamentDraw(TournamentDrawUseCase draws) {
        this.draws = draws;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DrawSnapshot start(long userId, long tournamentId, Map<Long, Integer> ratings) {
        return draws.start(userId, tournamentId, ratings);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DrawSnapshot redraw(
            long userId, long tournamentId, long drawId, Map<Long, Integer> ratings
    ) {
        return draws.redraw(userId, tournamentId, drawId, ratings);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public DrawSnapshot get(long userId, long tournamentId) {
        return draws.get(userId, tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DrawSnapshot confirmPots(long userId, long tournamentId, long drawId) {
        return draws.confirmPots(userId, tournamentId, drawId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DrawSnapshot confirm(long userId, long tournamentId, long drawId) {
        return draws.confirm(userId, tournamentId, drawId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Optional<DrawSnapshot> findConfirmed(long tournamentId) {
        return draws.findConfirmed(tournamentId);
    }
}
