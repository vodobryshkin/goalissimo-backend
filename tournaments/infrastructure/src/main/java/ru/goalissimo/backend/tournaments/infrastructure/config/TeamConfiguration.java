package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.tournaments.application.port.in.TeamSetupInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TeamSetupOutPort;
import ru.goalissimo.backend.tournaments.application.usecase.TeamSetupUseCase;

/**
 * Подключает сценарии работы с командами.
 */
@Configuration(proxyBeanMethods = false)
public class TeamConfiguration {

    /**
     * Создаёт входной порт подготовки команд организатором.
     *
     * @param organizers поиск профиля организатора
     * @param teams операции с командами
     * @return сценарии создания команды и назначения тренера
     */
    @Bean
    public TeamSetupInPort teamSetup(FindOrganizerOutPort organizers, TeamSetupOutPort teams) {
        return new TeamSetupUseCase(organizers, teams);
    }
}
