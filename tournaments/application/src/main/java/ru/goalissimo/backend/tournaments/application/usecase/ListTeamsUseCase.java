package ru.goalissimo.backend.tournaments.application.usecase;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.MyTeamSummary;
import ru.goalissimo.backend.tournaments.application.dto.TeamPage;
import ru.goalissimo.backend.tournaments.application.port.in.ListTeamsInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindTeamsOutPort;

/** Читает каталог команд по нормализованному поисковому запросу. */
public final class ListTeamsUseCase implements ListTeamsInPort {

    private final FindTeamsOutPort teams;

    /**
     * Создаёт сценарий просмотра каталога команд.
     *
     * @param teams порт чтения команд
     */
    public ListTeamsUseCase(FindTeamsOutPort teams) {
        this.teams = teams;
    }

    /** {@inheritDoc} */
    @Override
    public TeamPage list(String query, int page, int size) {
        return teams.findByTitle(query.strip(), page, size);
    }

    /** {@inheritDoc} */
    @Override
    public List<MyTeamSummary> listMine(long userId) {
        return teams.findByUserId(userId);
    }
}
