package ru.goalissimo.backend.tournaments.application.usecase;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import ru.goalissimo.backend.tournaments.application.dto.RescheduleMatchCommand;
import ru.goalissimo.backend.tournaments.application.dto.ScheduleDraft;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.exception.ScheduleDraftException;
import ru.goalissimo.backend.tournaments.application.exception.ScheduleDraftException.Reason;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleDraftInPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleDraftOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleOutPort;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.domain.model.ScheduleVenue;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;

/**
 * Проверяет и меняет черновик, публикует его после проверки общих ресурсов.
 */
public final class TournamentScheduleDraftUseCase implements TournamentScheduleDraftInPort {

    private final TournamentScheduleUseCase schedule;
    private final TournamentScheduleOutPort published;
    private final TournamentScheduleDraftOutPort drafts;

    /**
     * Создаёт сценарии работы с черновиком.
     *
     * @param schedule расчёт и проверки турнира
     * @param published опубликованные матчи и блокировки ресурсов
     * @param drafts хранение черновика
     */
    public TournamentScheduleDraftUseCase(
            TournamentScheduleUseCase schedule, TournamentScheduleOutPort published,
            TournamentScheduleDraftOutPort drafts
    ) {
        this.schedule = schedule;
        this.published = published;
        this.drafts = drafts;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ScheduleDraft generateDraft(long userId, long tournamentId, int durationMinutes) {
        schedule.requireOwner(userId, tournamentId, true);
        drafts.replace(tournamentId, schedule.plan(tournamentId, durationMinutes));
        return current(tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ScheduleDraft get(long userId, long tournamentId) {
        schedule.requireOwner(userId, tournamentId, false);
        return current(tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ScheduleDraft move(
            long userId, long tournamentId, long draftId, long matchId,
            RescheduleMatchCommand command
    ) {
        schedule.requireOwner(userId, tournamentId, true);
        var draft = active(tournamentId, draftId);
        var previous = draft.getMatches().stream().filter(match -> match.getId() == matchId)
                .findFirst().orElseThrow(() -> new ScheduleDraftException(
                        Reason.SCHEDULE_DRAFT_MATCH_NOT_FOUND)).getPlacement();
        var start = command.getStart().truncatedTo(ChronoUnit.MICROS);
        var duration = Duration.between(previous.getStart(), previous.getEnd());
        var moved = new MatchPlacement(previous.getPair(), command.getStadiumId(),
                start, start.plus(duration));
        var windows = windows(schedule.venues(tournamentId), moved.getStadiumId());
        var external = occupied(tournamentId, List.of(moved), false);
        var otherMatches = draft.getMatches().stream().filter(match -> match.getId() != matchId)
                .map(ScheduledMatch::getPlacement);
        moved.checkAvailability(windows, Stream.concat(external.stream(), otherMatches).toList());
        drafts.move(draftId, matchId, moved);
        return current(tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ScheduledMatch> publish(long userId, long tournamentId, long draftId) {
        schedule.requireOwner(userId, tournamentId, true);
        var draft = active(tournamentId, draftId);
        var placements = draft.getMatches().stream().map(ScheduledMatch::getPlacement).toList();
        var venues = schedule.venues(tournamentId);
        var checked = new ArrayList<>(occupied(tournamentId, placements, true));
        for (MatchPlacement match : placements) {
            match.checkAvailability(windows(venues, match.getStadiumId()), checked);
            checked.add(match);
        }
        published.save(tournamentId, placements);
        drafts.remove(draftId);
        return published.findAll(tournamentId);
    }

    private List<MatchPlacement> occupied(
            long tournamentId, List<MatchPlacement> placements, boolean lock
    ) {
        var teams = placements.stream().map(MatchPlacement::getPair)
                .flatMap(pair -> Stream.of(pair.getFirstTeamId(), pair.getSecondTeamId()))
                .distinct().sorted().toList();
        var stadiums = placements.stream().map(MatchPlacement::getStadiumId)
                .distinct().sorted().toList();
        if (lock) {
            published.lockResources(teams, stadiums);
        }
        return published.findOccupied(tournamentId, teams, stadiums);
    }

    private static List<StadiumWindow> windows(List<ScheduleVenue> venues, long stadiumId) {
        return venues.stream().filter(venue -> venue.getStadiumId() == stadiumId)
                .findFirst().orElseThrow(() -> new ScheduleDraftException(
                        Reason.SCHEDULE_DRAFT_STADIUM_NOT_LINKED)).getWindows();
    }

    private ScheduleDraft current(long tournamentId) {
        return drafts.find(tournamentId).orElseThrow(() ->
                new ScheduleDraftException(Reason.SCHEDULE_DRAFT_NOT_FOUND));
    }

    private ScheduleDraft active(long tournamentId, long draftId) {
        var draft = current(tournamentId);
        if (draft.getId() != draftId) {
            throw new ScheduleDraftException(Reason.SCHEDULE_DRAFT_STALE);
        }
        return draft;
    }
}
