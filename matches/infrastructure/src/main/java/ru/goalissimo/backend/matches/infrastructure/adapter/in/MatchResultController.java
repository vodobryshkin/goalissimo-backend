package ru.goalissimo.backend.matches.infrastructure.adapter.in;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Фиксация результата матча.
 */
@RestController
@RequestMapping(MatchResultController.RESULT_PATH)
public class MatchResultController {

    /**
     * Путь для фиксации результата матча.
     */
    public static final String RESULT_PATH = "/api/v1/matches/{matchId}/result";
}
