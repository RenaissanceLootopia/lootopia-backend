-- RG-24, ADR-002 : seul le hash SHA-256 du jeton de rafraîchissement est stocké, jamais sa valeur.
CREATE TABLE refresh_token (
    id          UUID         PRIMARY KEY,
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(64)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at  TIMESTAMPTZ  NOT NULL,
    revoked_at  TIMESTAMPTZ  NULL,
    CONSTRAINT ck_refresh_token_dates CHECK (expires_at > created_at)
);

CREATE UNIQUE INDEX ux_refresh_token_hash ON refresh_token (token_hash);
CREATE INDEX ix_refresh_token_user ON refresh_token (user_id);
