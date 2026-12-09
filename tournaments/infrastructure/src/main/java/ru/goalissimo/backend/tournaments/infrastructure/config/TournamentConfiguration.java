package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.tournaments.application.port.in.CreateTournamentInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SaveTournamentOutPort;
import ru.goalissimo.backend.tournaments.application.usecase.CreateTournamentUseCase;

/**
 * Подключает прикладные сценарии турниров к адаптерам.
 */
@Configuration(proxyBeanMethods = false)
public class TournamentConfiguration {

    /**
     * Создаёт входной порт создания турнира.
     *
     * @param organizers поиск профиля организатора
     * @param tournaments сохранение турнира
     * @return сценарий создания турнира
     */
    @Bean
    public CreateTournamentInPort createTournament(
            FindOrganizerOutPort organizers, SaveTournamentOutPort tournaments
    ) {
        return new CreateTournamentUseCase(organizers, tournaments);
    }
}
