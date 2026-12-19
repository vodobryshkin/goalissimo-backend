package ru.goalissimo.backend.statistics.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.statistics.application.port.in.GetTeamStatisticsInPort;
import ru.goalissimo.backend.statistics.application.port.out.FindTeamStatisticsOutPort;
import ru.goalissimo.backend.statistics.application.usecase.GetTeamStatisticsUseCase;

/** Подключает сценарии просмотра статистики. */
@Configuration(proxyBeanMethods = false)
public class StatisticsConfiguration {

    /**
     * Создаёт входной порт просмотра статистики команды.
     *
     * @param statistics порт расчёта статистики
     * @return сценарий просмотра статистики
     */
    @Bean
    public GetTeamStatisticsInPort getTeamStatistics(FindTeamStatisticsOutPort statistics) {
        return new GetTeamStatisticsUseCase(statistics, Clock.systemUTC());
    }
}
