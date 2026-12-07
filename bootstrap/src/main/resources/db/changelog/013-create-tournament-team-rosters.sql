--liquibase formatted sql

--changeset goalissimo:013-create-tournament-team-rosters
CREATE TABLE tournament_team_roster_players (
    tournament_id bigint NOT NULL REFERENCES tournaments (tournament_id),
    team_id bigint NOT NULL REFERENCES teams (team_id),
    player_id bigint NOT NULL REFERENCES players (player_id),
    PRIMARY KEY (tournament_id, team_id, player_id)
);
--rollback DROP TABLE tournament_team_roster_players;
