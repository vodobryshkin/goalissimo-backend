package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.tournaments.application.port.in.ConfirmTournamentRosterInPort;
import ru.goalissimo.backend.tournaments.application.port.in.ListTeamsInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TeamRosterInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TeamSetupInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindTeamsOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TeamRosterOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TeamSetupOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentRosterOutPort;
import ru.goalissimo.backend.tournaments.application.usecase.ConfirmTournamentRosterUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.ListTeamsUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.TeamRosterUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.TeamSetupUseCase;

/**
 * Подключает сценарии работы с командами.
 */
@Configuration(proxyBeanMethods = false)
public class TeamConfiguration {

    /**
     * Создаёт входной порт просмотра каталога.
     *
     * @param teams чтение каталога команд
     * @return сценарий просмотра команд
     */
    @Bean
    public ListTeamsInPort listTeams(FindTeamsOutPort teams) {
        return new ListTeamsUseCase(teams);
    }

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

    /**
     * Создаёт входной порт управления составом с транзакцией на одну операцию.
     *
     * @param teams чтение и изменение списка футболистов
     * @return сценарии управления составом команды
     */
    @Bean
    public TeamRosterInPort teamRoster(TeamRosterOutPort teams) {
        return new TransactionalTeamRoster(new TeamRosterUseCase(teams));
    }

    /**
     * Создаёт входной порт утверждения состава в транзакции.
     *
     * @param teams доступ к команде и текущему составу
     * @param confirmations чтение и сохранение снимка
     * @return сценарий утверждения состава для турнира
     */
    @Bean
    public ConfirmTournamentRosterInPort confirmTournamentRoster(
            TeamRosterOutPort teams, TournamentRosterOutPort confirmations
    ) {
        return new TransactionalTournamentRoster(
                new ConfirmTournamentRosterUseCase(teams, confirmations));
    }
}
