package ru.goalissimo.backend.matches.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.matches.application.port.in.ListUpcomingMatchesInPort;
import ru.goalissimo.backend.matches.application.port.out.FindUpcomingMatchesOutPort;
import ru.goalissimo.backend.matches.application.usecase.ListUpcomingMatchesUseCase;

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
}
