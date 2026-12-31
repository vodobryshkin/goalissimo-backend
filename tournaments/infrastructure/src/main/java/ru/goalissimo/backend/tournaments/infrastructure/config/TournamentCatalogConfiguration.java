package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.tournaments.application.port.in.ListTournamentsInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindTournamentsOutPort;

/** Подключает чтение общего каталога турниров. */
@Configuration(proxyBeanMethods = false)
public class TournamentCatalogConfiguration {

    /**
     * Создаёт входной порт чтения общего каталога турниров.
     *
     * @param tournaments чтение каталога
     * @return сценарий просмотра каталога турниров
     */
    @Bean
    public ListTournamentsInPort listTournaments(FindTournamentsOutPort tournaments) {
        return tournaments::findAll;
    }
}
