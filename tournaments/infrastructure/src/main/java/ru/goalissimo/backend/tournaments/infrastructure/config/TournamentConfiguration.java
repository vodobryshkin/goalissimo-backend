package ru.goalissimo.backend.tournaments.infrastructure.config;

import java.security.SecureRandom;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.tournaments.application.port.in.CreateTournamentInPort;
import ru.goalissimo.backend.tournaments.application.port.in.FindConfirmedTournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.FindTournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.application.port.in.ListMyTournamentsInPort;
import ru.goalissimo.backend.tournaments.application.port.in.SubmitTournamentApplicationInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindMyTournamentsOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.RemoveTournamentTeamOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SaveTournamentOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SubmitTournamentApplicationOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentDrawOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleDraftOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentStadiumsOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.application.usecase.CreateTournamentUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.RemoveTournamentTeamUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.SubmitTournamentApplicationUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.TournamentDrawUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.TournamentScheduleDraftUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.TournamentScheduleUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.TournamentStadiumsUseCase;
import ru.goalissimo.backend.tournaments.application.usecase.TournamentTeamsUseCase;
import ru.goalissimo.backend.tournaments.domain.service.DrawAlgorithm;
import ru.goalissimo.backend.tournaments.domain.service.SchedulePlanner;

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
     * Создаёт входной порт чтения турниров пользователя.
     *
     * @param tournaments чтение связанных турниров
     * @return сценарий просмотра турниров пользователя
     */
    @Bean
    public ListMyTournamentsInPort listMyTournaments(FindMyTournamentsOutPort tournaments) {
        return tournaments::findByUserId;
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

    /**
     * Создаёт порты жеребьёвки с общей транзакцией на одно изменение.
     *
     * @param organizers поиск профиля организатора
     * @param teams доступ к турниру и списку команд
     * @param draws хранение жеребьёвки
     * @return сценарии жеребьёвки и чтения подтверждённого результата для расписания
     */
    @Bean
    public TransactionalTournamentDraw tournamentDraw(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort teams,
            TournamentDrawOutPort draws
    ) {
        var algorithm = new DrawAlgorithm(new SecureRandom());
        return new TransactionalTournamentDraw(
                new TournamentDrawUseCase(organizers, teams, draws, algorithm));
    }

    /**
     * Создаёт входные порты управления стадионами и чтения доступности для расписания.
     *
     * @param organizers поиск профиля организатора
     * @param teams чтение и блокировка турнира
     * @param stadiums хранение реквизитов стадионов и окон доступности
     * @param matches чтение опубликованных матчей
     * @return сценарии управления стадионами и чтения доступности
     */
    @Bean
    public TransactionalTournamentStadiums tournamentStadiums(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort teams,
            TournamentStadiumsOutPort stadiums, TournamentScheduleOutPort matches
    ) {
        return new TransactionalTournamentStadiums(
                new TournamentStadiumsUseCase(organizers, teams, stadiums, matches));
    }

    /**
     * Создаёт транзакционные сценарии расписания турнира.
     *
     * @param organizers поиск профиля организатора
     * @param teams чтение и блокировка турнира
     * @param draws чтение утверждённой жеребьёвки
     * @param stadiums чтение доступности площадок
     * @param matches хранение расписания и блокировка ресурсов
     * @param drafts хранение черновых версий
     * @return входные порты расписания и черновиков
     */
    @Bean
    public TransactionalTournamentSchedule tournamentSchedule(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort teams,
            FindConfirmedTournamentDrawInPort draws, FindTournamentStadiumsInPort stadiums,
            TournamentScheduleOutPort matches, TournamentScheduleDraftOutPort drafts
    ) {
        var schedule = new TournamentScheduleUseCase(organizers, teams, draws, stadiums, matches,
                new SchedulePlanner());
        return new TransactionalTournamentSchedule(schedule,
                new TournamentScheduleDraftUseCase(schedule, matches, drafts));
    }
}
