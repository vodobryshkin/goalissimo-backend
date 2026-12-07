package ru.goalissimo.backend.tournaments.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.tournaments.application.port.in.CreateTournamentInPort;
import ru.goalissimo.backend.tournaments.application.port.in.SubmitTournamentApplicationInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.RemoveTournamentTeamOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SaveTournamentOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SubmitTournamentApplicationOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.application.usecase.CreateTournamentUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.RemoveTournamentTeamUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.SubmitTournamentApplicationUseCase;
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
     * Создаёт входные порты работы с составом турнира с расчётом даты в UTC.
     *
     * @param organizers поиск профиля организатора
     * @param teams чтение и сохранение состава турнира
     * @param removals удаление связи команды с турниром
     * @return сценарии просмотра и изменения состава турнира
     */
    @Bean
    public TransactionalTournamentTeams tournamentTeams(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort teams,
            RemoveTournamentTeamOutPort removals
    ) {
        var clock = Clock.systemUTC();
        var teamsUseCase = new TournamentTeamsUseCase(organizers, teams, clock);
        var removalUseCase = new RemoveTournamentTeamUseCase(organizers, teams, removals, clock);
        return new TransactionalTournamentTeams(teamsUseCase, removalUseCase);
    }

    /**
     * Создаёт входной порт подачи заявки в транзакции.
     *
     * @param applications проверки и сохранение заявок
     * @return сценарий подачи заявки на участие
     */
    @Bean
    public SubmitTournamentApplicationInPort submitTournamentApplication(
            SubmitTournamentApplicationOutPort applications
    ) {
        var useCase = new SubmitTournamentApplicationUseCase(applications);
        return new TransactionalTournamentApplication(useCase);
    }
}
