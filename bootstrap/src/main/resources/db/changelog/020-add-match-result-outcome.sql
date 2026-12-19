--liquibase formatted sql

--changeset goalissimo:020-add-match-result-outcome
ALTER TABLE matches
    ADD COLUMN result varchar,
    ADD CONSTRAINT matches_result_outcome_check CHECK (
        result IS NULL
        OR (
            result_confirmed_at IS NOT NULL
            AND CASE result
                WHEN 'FIRST_TEAM_WIN_REGULATION' THEN first_team_score > second_team_score
                WHEN 'SECOND_TEAM_WIN_REGULATION' THEN second_team_score > first_team_score
                WHEN 'FIRST_TEAM_WIN_EXTRA_TIME' THEN first_team_score > second_team_score
                WHEN 'SECOND_TEAM_WIN_EXTRA_TIME' THEN second_team_score > first_team_score
                WHEN 'FIRST_TEAM_WIN_PENALTIES' THEN first_team_score = second_team_score
                WHEN 'SECOND_TEAM_WIN_PENALTIES' THEN first_team_score = second_team_score
                WHEN 'DRAW_REGULATION' THEN first_team_score = second_team_score
                ELSE FALSE
            END
        )
    );

--rollback ALTER TABLE matches DROP CONSTRAINT matches_result_outcome_check, DROP COLUMN result;
