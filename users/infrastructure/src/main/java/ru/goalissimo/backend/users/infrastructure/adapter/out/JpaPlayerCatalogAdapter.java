package ru.goalissimo.backend.users.infrastructure.adapter.out;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.users.application.dto.PlayerPage;
import ru.goalissimo.backend.users.application.port.out.FindPlayersOutPort;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.persistence.repository.PlayerCatalogRepository;

/** Читает каталог игроков из PostgreSQL. */
@Repository
public class JpaPlayerCatalogAdapter implements FindPlayersOutPort {

    private final PlayerCatalogRepository players;

    /**
     * Создаёт адаптер каталога игроков.
     *
     * @param players репозиторий каталога
     */
    public JpaPlayerCatalogAdapter(PlayerCatalogRepository players) {
        this.players = players;
    }

    /** {@inheritDoc} */
    @Override
    public PlayerPage find(String query, int page, int size) {
        var pageable = PageRequest.of(page, size);
        var result = players.findPlayers(UserRole.ROLE_PLAYER.name(), query, pageable);
        return new PlayerPage(
                result.getContent(), page, size, result.getTotalElements(), result.getTotalPages());
    }
}
