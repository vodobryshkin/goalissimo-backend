package ru.goalissimo.backend.tournaments.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.tournaments.application.port.in.CreateTournamentInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SaveTournamentOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.application.usecase.CreateTournamentUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.TournamentTeamsUseCase;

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

    /**
     * Создаёт входной порт работы с составом турнира с расчётом даты в UTC.
     *
     * @param organizers поиск профиля организатора
     * @param teams чтение и сохранение состава турнира
     * @return сценарии просмотра состава и добавления команды
     */
    @Bean
    public TournamentTeamsInPort tournamentTeams(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort teams
    ) {
        var useCase = new TournamentTeamsUseCase(organizers, teams, Clock.systemUTC());
        return new TransactionalTournamentTeams(useCase);
    }
}
