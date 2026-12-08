--liquibase formatted sql

--changeset goalissimo:007-create-user-sessions
CREATE TABLE user_sessions (
    session_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id bigint NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL,
    revoked boolean NOT NULL DEFAULT false
);

CREATE INDEX user_sessions_user_id_idx ON user_sessions (user_id);

CREATE TABLE user_refresh_tokens (
    token_hash char(64) PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES user_sessions (session_id) ON DELETE CASCADE,
    used boolean NOT NULL DEFAULT false
);

CREATE INDEX user_refresh_tokens_session_id_idx ON user_refresh_tokens (session_id);
CREATE UNIQUE INDEX user_refresh_tokens_active_idx ON user_refresh_tokens (session_id) WHERE NOT used;

--rollback DROP TABLE user_refresh_tokens;
--rollback DROP TABLE user_sessions;
