package ru.goalissimo.backend.tournaments.application.usecase;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentStadiumCommand;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.PublishedMatchWindowException;
import ru.goalissimo.backend.tournaments.application.exception.StadiumAccessException;
import ru.goalissimo.backend.tournaments.application.exception.StadiumAccessException.Reason;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.FindTournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentStadiumsOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

/**
 * Управляет привязками площадок и окнами доступности турнира.
 */
public final class TournamentStadiumsUseCase
        implements TournamentStadiumsInPort, FindTournamentStadiumsInPort {

    private final FindOrganizerOutPort organizers;
    private final TournamentTeamsOutPort tournaments;
    private final TournamentScheduleOutPort matches;
    private final TournamentStadiumsOutPort stadiums;

    /**
     * Создаёт сценарии работы с площадками.
     *
     * @param organizers поиск профиля организатора
     * @param tournaments чтение и блокировка турнира
     * @param stadiums хранение площадок и окон доступности
     * @param matches чтение опубликованных матчей
     */
    public TournamentStadiumsUseCase(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort tournaments,
            TournamentStadiumsOutPort stadiums, TournamentScheduleOutPort matches
    ) {
        this.organizers = organizers;
        this.tournaments = tournaments;
        this.matches = matches;
        this.stadiums = stadiums;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentStadium create(
            long userId, long tournamentId, CreateTournamentStadiumCommand command
    ) {
        long organizerId = requireOwner(userId, tournamentId, true);
        long stadiumId = stadiums.attach(tournamentId, organizerId, command.getDetails());
        stadiums.append(tournamentId, stadiumId, command.getWindows());
        return attached(tournamentId, stadiumId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TournamentStadium> list(long userId, long tournamentId) {
        requireOwner(userId, tournamentId, false);
        return stadiums.findAll(tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentStadium addWindow(
            long userId, long tournamentId, long stadiumId, StadiumWindow window
    ) {
        requireOwner(userId, tournamentId, true);
        requireAttachment(tournamentId, stadiumId);
        stadiums.append(tournamentId, stadiumId, List.of(window));
        return attached(tournamentId, stadiumId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentStadium update(
            long userId, long tournamentId, long stadiumId, StadiumDetails details
    ) {
        long organizerId = requireOwner(userId, tournamentId, true);
        requireAttachment(tournamentId, stadiumId);
        if (!stadiums.updateDetails(stadiumId, organizerId, details)) {
            throw new StadiumAccessException(Reason.STADIUM_OWNER_REQUIRED);
        }
        return attached(tournamentId, stadiumId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TournamentStadium> findForScheduling(long tournamentId) {
        return stadiums.findAll(tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentStadium changeWindow(
            long userId, long tournamentId, long stadiumId,
            StadiumWindow original, StadiumWindow replacement
    ) {
        // Публикация и генерация берут ту же блокировку до чтения доступности.
        requireOwner(userId, tournamentId, true);
        if (!stadiums.removeWindow(tournamentId, stadiumId, original)) {
            throw new StadiumAccessException(Reason.STADIUM_WINDOW_NOT_FOUND);
        }
        if (replacement != null) {
            stadiums.append(tournamentId, stadiumId, List.of(replacement));
        }
        var updated = attached(tournamentId, stadiumId);
        for (var match : matches.findAll(tournamentId)) {
            var placement = match.getPlacement();
            if (placement.getStadiumId() == stadiumId
                    && placement.losesCoverage(original, updated.getWindows())) {
                throw new PublishedMatchWindowException(match.getId());
            }
        }
        return updated;
    }

    private long requireOwner(long userId, long tournamentId, boolean lock) {
        long organizerId = organizers.findIdByUserId(userId)
                .orElseThrow(OrganizerProfileNotFoundException::new);
        var tournament = lock ? tournaments.findTournamentForUpdate(tournamentId)
                : tournaments.findTournament(tournamentId);
        tournament.orElseThrow(TournamentNotFoundException::new).checkOrganizer(organizerId);
        return organizerId;
    }

    private void requireAttachment(long tournamentId, long stadiumId) {
        if (!stadiums.isAttached(tournamentId, stadiumId)) {
            throw new StadiumAccessException(Reason.STADIUM_NOT_LINKED);
        }
    }

    private TournamentStadium attached(long tournamentId, long stadiumId) {
        return stadiums.find(tournamentId, stadiumId)
                .orElseThrow(() -> new StadiumAccessException(Reason.STADIUM_NOT_LINKED));
    }
}
