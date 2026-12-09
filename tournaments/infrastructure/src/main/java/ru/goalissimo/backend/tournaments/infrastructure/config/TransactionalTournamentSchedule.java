package ru.goalissimo.backend.tournaments.infrastructure.config;

import java.util.List;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.RescheduleMatchCommand;
import ru.goalissimo.backend.tournaments.application.dto.ScheduleDraft;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleDraftInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleInPort;

/**
 * Сохраняет расписание атомарно под блокировками турнира, команд и площадок.
 */
public class TransactionalTournamentSchedule
        implements TournamentScheduleInPort, TournamentScheduleDraftInPort {

    private final TournamentScheduleInPort schedule;
    private final TournamentScheduleDraftInPort drafts;

    /**
     * Создаёт транзакционный сценарий расписания.
     *
     * @param schedule прикладной сценарий
     * @param drafts сценарии черновика
     */
    public TransactionalTournamentSchedule(
            TournamentScheduleInPort schedule, TournamentScheduleDraftInPort drafts
    ) {
        this.schedule = schedule;
        this.drafts = drafts;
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

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ScheduleDraft generateDraft(long userId, long tournamentId, int durationMinutes) {
        return drafts.generateDraft(userId, tournamentId, durationMinutes);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ScheduleDraft get(long userId, long tournamentId) {
        return drafts.get(userId, tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ScheduleDraft move(
            long userId, long tournamentId, long draftId, long matchId,
            RescheduleMatchCommand command
    ) {
        return drafts.move(userId, tournamentId, draftId, matchId, command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<ScheduledMatch> publish(long userId, long tournamentId, long draftId) {
        return drafts.publish(userId, tournamentId, draftId);
    }
}
