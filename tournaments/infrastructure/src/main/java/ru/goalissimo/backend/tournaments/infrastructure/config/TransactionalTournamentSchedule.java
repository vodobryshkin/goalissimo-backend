package ru.goalissimo.backend.tournaments.infrastructure.config;

import java.util.List;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleInPort;

/**
 * Сохраняет расписание атомарно под блокировками турнира, команд и площадок.
 */
public class TransactionalTournamentSchedule implements TournamentScheduleInPort {

    private final TournamentScheduleInPort schedule;

    /**
     * Создаёт транзакционный сценарий расписания.
     *
     * @param schedule прикладной сценарий
     */
    public TransactionalTournamentSchedule(TournamentScheduleInPort schedule) {
        this.schedule = schedule;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<ScheduledMatch> generate(long userId, long tournamentId, int durationMinutes) {
        return schedule.generate(userId, tournamentId, durationMinutes);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public List<ScheduledMatch> list(long userId, long tournamentId) {
        return schedule.list(userId, tournamentId);
    }
}
