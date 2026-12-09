package ru.goalissimo.backend.tournaments.infrastructure.config;

import java.util.List;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeamsResult;
import ru.goalissimo.backend.tournaments.application.port.in.RemoveTournamentTeamInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;

/**
 * Задаёт границы транзакций для работы с составом турнира.
 */
public class TransactionalTournamentTeams
        implements TournamentTeamsInPort, RemoveTournamentTeamInPort {

    private final TournamentTeamsInPort delegate;
    private final RemoveTournamentTeamInPort removals;

    /**
     * Создаёт обёртку для прикладных сценариев работы с составом.
     *
     * @param delegate просмотр состава и добавление команд
     * @param removals удаление команды из состава
     */
    public TransactionalTournamentTeams(
            TournamentTeamsInPort delegate, RemoveTournamentTeamInPort removals
    ) {
        this.delegate = delegate;
        this.removals = removals;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TournamentTeamsResult list(long userId, long tournamentId) {
        return delegate.list(userId, tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public List<TournamentTeam> add(long userId, long tournamentId, long teamId) {
        return delegate.add(userId, tournamentId, teamId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public List<TournamentTeam> remove(long userId, long tournamentId, long teamId) {
        return removals.remove(userId, tournamentId, teamId);
    }
}
