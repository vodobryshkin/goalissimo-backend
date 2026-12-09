--liquibase formatted sql

--changeset goalissimo:012-create-teams-players
CREATE TABLE teams_players (
    team_id bigint NOT NULL REFERENCES teams (team_id),
    player_id bigint NOT NULL REFERENCES players (player_id),
    PRIMARY KEY (team_id, player_id)
);
--rollback DROP TABLE teams_players;
