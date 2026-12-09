--liquibase formatted sql

--changeset goalissimo:010-create-teams-tournaments
CREATE TABLE teams_tournaments (
    tournament_id bigint NOT NULL REFERENCES tournaments (tournament_id),
    team_id bigint NOT NULL REFERENCES teams (team_id),
    PRIMARY KEY (tournament_id, team_id)
);

--rollback DROP TABLE teams_tournaments;
