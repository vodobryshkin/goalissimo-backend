package ru.goalissimo.backend.matches.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.matches.application.port.in.AssignMatchRefereeInPort;
import ru.goalissimo.backend.matches.application.port.in.ConfirmMatchResultInPort;
import ru.goalissimo.backend.matches.application.port.in.ListUpcomingMatchesInPort;
import ru.goalissimo.backend.matches.application.port.in.MatchEventsInPort;
import ru.goalissimo.backend.matches.application.port.in.ReadMatchCatalogInPort;
import ru.goalissimo.backend.matches.application.port.out.FindUpcomingMatchesOutPort;
import ru.goalissimo.backend.matches.application.port.out.MatchEventsOutPort;
import ru.goalissimo.backend.matches.application.port.out.MatchRefereeOutPort;
import ru.goalissimo.backend.matches.application.port.out.MatchResultOutPort;
import ru.goalissimo.backend.matches.application.port.out.ReadMatchCatalogOutPort;
import ru.goalissimo.backend.matches.application.usecase.AssignMatchRefereeUseCase;
import ru.goalissimo.backend.matches.application.usecase.ConfirmMatchResultUseCase;
import ru.goalissimo.backend.matches.application.usecase.ListUpcomingMatchesUseCase;
import ru.goalissimo.backend.matches.application.usecase.MatchEventsUseCase;
import ru.goalissimo.backend.matches.application.usecase.ReadMatchCatalogUseCase;

/**
 * Подключает прикладные сценарии матчей к Spring.
 */
@Configuration(proxyBeanMethods = false)
public class MatchesConfiguration {

    /**
     * Создаёт сценарий просмотра ближайших матчей.
     *
     * @param matches хранилище опубликованных матчей
     * @return сценарий просмотра матчей
     */
    @Bean
    public ListUpcomingMatchesInPort listUpcomingMatches(FindUpcomingMatchesOutPort matches) {
        return new ListUpcomingMatchesUseCase(matches, Clock.systemUTC());
    }

    /**
     * Создаёт сценарии просмотра событий матча.
     *
     * @param events хранилище событий матчей
     * @return сценарии чтения событий
     */
    @Bean
    public MatchEventsInPort matchEvents(MatchEventsOutPort events) {
        return new MatchEventsUseCase(events, Clock.systemUTC());
    }

    /**
     * Создаёт сценарий назначения судьи.
     *
     * @param store хранилище назначений
     * @return сценарий назначения судьи матча
     */
    @Bean
    public AssignMatchRefereeInPort assignMatchReferee(MatchRefereeOutPort store) {
        return new AssignMatchRefereeUseCase(store);
    }

    /** Подключает сценарий подтверждения результата матча. */
    @Bean
    public ConfirmMatchResultInPort confirmMatchResult(MatchResultOutPort results) {
        return new ConfirmMatchResultUseCase(results, Clock.systemUTC());
    }

    /** Подключает чтение результатов и карточек опубликованных матчей. */
    @Bean
    public ReadMatchCatalogInPort readMatchCatalog(ReadMatchCatalogOutPort matches) {
        return new ReadMatchCatalogUseCase(matches, Clock.systemUTC());
    }
}
