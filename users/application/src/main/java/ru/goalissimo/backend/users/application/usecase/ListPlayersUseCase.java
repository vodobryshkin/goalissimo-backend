package ru.goalissimo.backend.users.application.usecase;

import ru.goalissimo.backend.users.application.dto.PlayerPage;
import ru.goalissimo.backend.users.application.port.in.ListPlayersInPort;
import ru.goalissimo.backend.users.application.port.out.FindPlayersOutPort;

/** Читает каталог игроков по нормализованному поисковому запросу. */
public final class ListPlayersUseCase implements ListPlayersInPort {

    private final FindPlayersOutPort players;

    /**
     * Создаёт сценарий просмотра каталога игроков.
     *
     * @param players порт чтения каталога
     */
    public ListPlayersUseCase(FindPlayersOutPort players) {
        this.players = players;
    }

    /** {@inheritDoc} */
    @Override
    public PlayerPage list(String query, int page, int size) {
        return players.find(query.strip(), page, size);
    }
}
