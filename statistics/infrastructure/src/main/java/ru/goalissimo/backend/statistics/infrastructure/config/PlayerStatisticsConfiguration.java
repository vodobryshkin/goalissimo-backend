package ru.goalissimo.backend.statistics.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.statistics.application.port.in.GetPlayerStatisticsInPort;
import ru.goalissimo.backend.statistics.application.port.out.FindPlayerStatisticsOutPort;
import ru.goalissimo.backend.statistics.application.usecase.GetPlayerStatisticsUseCase;

/** Подключает сценарий просмотра статистики игроков. */
@Configuration(proxyBeanMethods = false)
public class PlayerStatisticsConfiguration {

    /**
     * Создаёт входной порт просмотра статистики игрока.
     *
     * @param statistics порт подсчёта голов
     * @return сценарий просмотра статистики
     */
    @Bean
    public GetPlayerStatisticsInPort getPlayerStatistics(FindPlayerStatisticsOutPort statistics) {
        return new GetPlayerStatisticsUseCase(statistics, Clock.systemUTC());
    }
}
