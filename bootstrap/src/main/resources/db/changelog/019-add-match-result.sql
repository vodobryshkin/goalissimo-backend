--liquibase formatted sql

--changeset goalissimo:019-add-match-result
ALTER TABLE matches
    ADD COLUMN first_team_score integer,
    ADD COLUMN second_team_score integer,
    ADD COLUMN result_confirmed_at timestamptz,
    ADD CONSTRAINT matches_result_check CHECK (
        (
            first_team_score IS NULL
            AND second_team_score IS NULL
            AND result_confirmed_at IS NULL
        )
        OR (
            first_team_score IS NOT NULL
            AND second_team_score IS NOT NULL
            AND result_confirmed_at IS NOT NULL
            AND first_team_score >= 0
            AND second_team_score >= 0
        )
    );

--rollback ALTER TABLE matches DROP CONSTRAINT matches_result_check, DROP COLUMN first_team_score, DROP COLUMN second_team_score, DROP COLUMN result_confirmed_at;
