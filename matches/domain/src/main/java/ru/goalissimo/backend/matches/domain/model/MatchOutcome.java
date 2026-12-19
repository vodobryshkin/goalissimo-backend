package ru.goalissimo.backend.matches.domain.model;

/** Исход завершённого матча. */
public enum MatchOutcome {
    FIRST_TEAM_WIN_REGULATION,
    SECOND_TEAM_WIN_REGULATION,
    FIRST_TEAM_WIN_EXTRA_TIME,
    SECOND_TEAM_WIN_EXTRA_TIME,
    FIRST_TEAM_WIN_PENALTIES,
    SECOND_TEAM_WIN_PENALTIES,
    DRAW_REGULATION;

    /**
     * Проверяет исход по игровому счёту. Удары в серии пенальти в него не входят.
     *
     * @param firstTeamScore игровой счёт первой команды
     * @param secondTeamScore игровой счёт второй команды
     * @return соответствует ли исход счёту
     */
    public boolean matchesScore(int firstTeamScore, int secondTeamScore) {
        return switch (this) {
            case FIRST_TEAM_WIN_REGULATION, FIRST_TEAM_WIN_EXTRA_TIME ->
                    firstTeamScore > secondTeamScore;
            case SECOND_TEAM_WIN_REGULATION, SECOND_TEAM_WIN_EXTRA_TIME ->
                    secondTeamScore > firstTeamScore;
            case FIRST_TEAM_WIN_PENALTIES, SECOND_TEAM_WIN_PENALTIES, DRAW_REGULATION ->
                    firstTeamScore == secondTeamScore;
        };
    }
}
