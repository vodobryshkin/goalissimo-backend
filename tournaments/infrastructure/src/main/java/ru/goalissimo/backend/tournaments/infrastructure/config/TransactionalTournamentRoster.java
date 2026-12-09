package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.TournamentRosterResult;
import ru.goalissimo.backend.tournaments.application.port.in.ConfirmTournamentRosterInPort;

/**
 * Объединяет проверки и создание снимка состава в одной транзакции.
 */
@Transactional(isolation = Isolation.READ_COMMITTED)
public class TransactionalTournamentRoster implements ConfirmTournamentRosterInPort {

    private final ConfirmTournamentRosterInPort delegate;

    /**
     * Создаёт транзакционный порт подтверждения состава.
     *
     * @param delegate прикладной сценарий утверждения состава
     */
    public TransactionalTournamentRoster(ConfirmTournamentRosterInPort delegate) {
        this.delegate = delegate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentRosterResult confirm(long userId, long tournamentId, long teamId) {
        return delegate.confirm(userId, tournamentId, teamId);
    }
}
