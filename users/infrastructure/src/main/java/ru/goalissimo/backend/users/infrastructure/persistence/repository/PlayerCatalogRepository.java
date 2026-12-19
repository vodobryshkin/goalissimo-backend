package ru.goalissimo.backend.users.infrastructure.persistence.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.users.application.dto.PlayerSummary;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.PlayerEntity;

/** Чтение каталога по учётным записям, ролям и профилям игроков. */
@FunctionalInterface
public interface PlayerCatalogRepository extends Repository<PlayerEntity, Long> {

    /** Отображаемое имя используется одинаково при выдаче, поиске и сортировке. */
    String DISPLAY_NAME = "COALESCE(NULLIF(BTRIM(u.full_name), ''), u.username)";

    /** Проверяет совпадение хотя бы в одной команде игрока. */
    String MATCHING_TEAM =
            """
                OR EXISTS (
                    SELECT 1
                    FROM teams_players tp
                    JOIN teams t ON t.team_id = tp.team_id
                    WHERE tp.player_id = p.player_id
                        AND STRPOS(LOWER(t.title), LOWER(:query)) > 0
                )
            """;

    /** Общий фильтр запроса страницы и подсчёта результатов. */
    String FILTER =
            """
            FROM players p
            JOIN users u ON u.user_id = p.user_id
            JOIN authorities a ON a.user_id = p.user_id AND a.authority_title = :role
            WHERE :query = ''
            """
            + "    OR STRPOS(LOWER(" + DISPLAY_NAME + "), LOWER(:query)) > 0\n"
            + MATCHING_TEAM;

    /** Ограничивает выборку заданной ролью и применяет поиск до пагинации. */
    @Query(
            value = "SELECT p.player_id, " + DISPLAY_NAME + ", u.avatar_link " + FILTER
                    + "ORDER BY LOWER(" + DISPLAY_NAME + "), p.player_id",
            countQuery = "SELECT COUNT(*) " + FILTER,
            nativeQuery = true
    )
    Page<PlayerSummary> findPlayers(
            @Param("role") String role, @Param("query") String query, Pageable pageable
    );
}
