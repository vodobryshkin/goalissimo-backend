package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/**
 * HTTP-запрос на создание турнира.
 */
@Data
public class CreateTournamentRequest {

    /**
     * Название турнира.
     */
    @NotBlank
    private String title;

    /**
     * Необязательное описание турнира.
     */
    private String description;

    /**
     * Число игроков одной команды в матче.
     */
    @NotNull
    private Integer playersPerTeam;

    /**
     * Плановое число команд.
     */
    @NotNull
    private Integer plannedTeamCount;

    /**
     * Формат проведения турнира.
     */
    @NotNull
    private TournamentFormat format;

    /**
     * Число групп, обязательное для кубка с групповым этапом.
     */
    private Integer groupCount;

    /**
     * Необязательная дата начала турнира.
     */
    private LocalDate startDate;
}
