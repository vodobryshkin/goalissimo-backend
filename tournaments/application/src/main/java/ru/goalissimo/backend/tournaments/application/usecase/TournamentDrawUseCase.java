package ru.goalissimo.backend.tournaments.application.usecase;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import ru.goalissimo.backend.tournaments.application.dto.DrawPhase;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException.Reason;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.FindConfirmedTournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentDrawOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.model.DrawLayout;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.domain.service.DrawAlgorithm;

/**
 * Управляет черновиком жеребьёвки, корзинами и утверждённым результатом.
 */
public final class TournamentDrawUseCase
        implements TournamentDrawInPort, FindConfirmedTournamentDrawInPort {

    private final FindOrganizerOutPort organizers;
    private final TournamentTeamsOutPort teams;
    private final TournamentDrawOutPort draws;
    private final DrawAlgorithm algorithm;

    /**
     * Создаёт сценарии жеребьёвки.
     *
     * @param organizers поиск профиля организатора
     * @param teams доступ к турниру и его участникам
     * @param draws хранение жеребьёвки
     * @param algorithm правила распределения
     */
    public TournamentDrawUseCase(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort teams,
            TournamentDrawOutPort draws, DrawAlgorithm algorithm
    ) {
        this.organizers = organizers;
        this.teams = teams;
        this.draws = draws;
        this.algorithm = algorithm;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DrawSnapshot start(long userId, long tournamentId, Map<Long, Integer> ratings) {
        var tournament = ownedTournament(userId, tournamentId, true);
        long revision = draws.rosterRevision(tournamentId);
        var existing = draws.find(tournamentId).orElse(null);
        if (existing != null && (existing.getPhase() == DrawPhase.CONFIRMED
                || existing.getRosterRevision() == revision)) {
            return existing;
        }
        return prepare(tournamentId, tournament, revision, ratings);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DrawSnapshot redraw(
            long userId, long tournamentId, long drawId, Map<Long, Integer> ratings
    ) {
        var tournament = ownedTournament(userId, tournamentId, true);
        var current = upToDate(tournamentId, drawId);
        if (current.getPhase() == DrawPhase.CONFIRMED) {
            throw new DrawStateException(Reason.DRAW_ALREADY_CONFIRMED);
        }
        return prepare(tournamentId, tournament, current.getRosterRevision(), ratings);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DrawSnapshot get(long userId, long tournamentId) {
        ownedTournament(userId, tournamentId, false);
        return prepared(tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DrawSnapshot confirmPots(long userId, long tournamentId, long drawId) {
        var tournament = ownedTournament(userId, tournamentId, true);
        var current = upToDate(tournamentId, drawId);
        if (current.getPots().isEmpty()) {
            throw new DrawStateException(Reason.DRAW_POTS_NOT_PREPARED);
        }
        if (current.getPhase() != DrawPhase.POTS_READY) {
            return current;
        }
        var layout = algorithm.draw(tournament, participantIds(tournamentId), current.getPots());
        return advance(current, DrawPhase.DRAFT, layout);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DrawSnapshot confirm(long userId, long tournamentId, long drawId) {
        ownedTournament(userId, tournamentId, true);
        var current = upToDate(tournamentId, drawId);
        return switch (current.getPhase()) {
            case POTS_READY -> throw new DrawStateException(Reason.DRAW_POTS_CONFIRMATION_REQUIRED);
            case DRAFT -> advance(current, DrawPhase.CONFIRMED, current.getLayout());
            case CONFIRMED -> current;
        };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<DrawSnapshot> findConfirmed(long tournamentId) {
        return draws.find(tournamentId).filter(draw -> draw.getPhase() == DrawPhase.CONFIRMED);
    }

    private DrawSnapshot prepare(
            long tournamentId, Tournament tournament, long revision, Map<Long, Integer> ratings
    ) {
        var ids = participantIds(tournamentId);
        if (ratings.isEmpty()) {
            var layout = algorithm.draw(tournament, ids, List.of());
            long id = draws.replace(tournamentId, revision, DrawPhase.DRAFT, List.of(), layout);
            return new DrawSnapshot(id, tournamentId, revision, DrawPhase.DRAFT, List.of(), layout);
        }
        var pots = algorithm.preparePots(tournament, ids, ratings);
        long id = draws.replace(tournamentId, revision, DrawPhase.POTS_READY, pots, null);
        return new DrawSnapshot(id, tournamentId, revision, DrawPhase.POTS_READY, pots, null);
    }

    private DrawSnapshot upToDate(long tournamentId, long drawId) {
        var current = prepared(tournamentId);
        if (current.getId() != drawId
                || current.getRosterRevision() != draws.rosterRevision(tournamentId)) {
            throw new DrawStateException(Reason.DRAW_STALE);
        }
        return current;
    }

    private DrawSnapshot prepared(long tournamentId) {
        return draws.find(tournamentId)
                .orElseThrow(() -> new DrawStateException(Reason.DRAW_NOT_FOUND));
    }

    private DrawSnapshot advance(DrawSnapshot current, DrawPhase phase, DrawLayout layout) {
        var next = new DrawSnapshot(current.getId(), current.getTournamentId(),
                current.getRosterRevision(), phase, current.getPots(), layout);
        draws.update(next);
        return next;
    }

    private Tournament ownedTournament(long userId, long tournamentId, boolean lock) {
        long organizerId = organizers.findIdByUserId(userId)
                .orElseThrow(OrganizerProfileNotFoundException::new);
        var stored = lock ? teams.findTournamentForUpdate(tournamentId)
                : teams.findTournament(tournamentId);
        var tournament = stored.orElseThrow(TournamentNotFoundException::new);
        tournament.checkOrganizer(organizerId);
        return tournament;
    }

    private List<Long> participantIds(long tournamentId) {
        return teams.findParticipants(tournamentId).stream().map(TournamentTeam::getId).toList();
    }
}
