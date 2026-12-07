package ru.goalissimo.backend.tournaments.domain.model;

import lombok.Getter;

/**
 * Две команды одного матча в порядке жеребьёвки.
 */
@Getter
public final class MatchPair {

    private final long firstTeamId;
    private final long secondTeamId;

    /**
     * Создаёт пару команд.
     *
     * @param firstTeamId первая команда
     * @param secondTeamId вторая команда
     */
    public MatchPair(long firstTeamId, long secondTeamId) {
        this.firstTeamId = firstTeamId;
        this.secondTeamId = secondTeamId;
    }

    /**
     * Проверяет, входит ли в обе пары хотя бы одна общая команда.
     *
     * @param other пара соперников другого матча
     * @return true, если есть общая команда
     */
    public boolean sharesTeam(MatchPair other) {
        return firstTeamId == other.firstTeamId || firstTeamId == other.secondTeamId
                || secondTeamId == other.firstTeamId || secondTeamId == other.secondTeamId;
    }
}
