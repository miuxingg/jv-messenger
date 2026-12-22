-- Initial schema: users and refresh tokens.
-- Generated from UserEntity and RefreshTokenEntity, then tidied by hand.

CREATE TABLE users (
    id          UUID                        NOT NULL,
    username    VARCHAR(25)                 NOT NULL,
    password    VARCHAR(255)                NOT NULL,
    role        VARCHAR(10)                 NOT NULL,
    created_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username)
);

CREATE TABLE refresh_token (
    id          VARCHAR(255)                NOT NULL,
    user_id     UUID                        NOT NULL,
    token_hash  VARCHAR(255)                NOT NULL,
    expired_at  TIMESTAMP(6) WITH TIME ZONE,
    revoked     BOOLEAN                     NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_refresh_token PRIMARY KEY (id),
    CONSTRAINT uk_refresh_token_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- Postgres does not index foreign key columns automatically.
CREATE INDEX idx_refresh_token_user_id ON refresh_token (user_id);
