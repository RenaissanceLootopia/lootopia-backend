-- EF-010, EF-011, EF-012 : chasse créée par un Organisateur, en brouillon jusqu'à sa publication (RG-05).
CREATE TABLE hunt (
    id            UUID           PRIMARY KEY,
    -- RG-21 : à la suppression du compte, les chasses publiées sont conservées sans lien avec lui.
    owner_id      UUID           NULL REFERENCES users (id) ON DELETE SET NULL,
    -- RG-26 : longueurs maximales, aussi contrôlées par l'API
    title         VARCHAR(100)   NOT NULL,
    description   VARCHAR(2000)  NULL,
    location      VARCHAR(100)   NULL,
    badge_label   VARCHAR(60)    NOT NULL,
    status        VARCHAR(20)    NOT NULL DEFAULT 'BROUILLON',
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    published_at  TIMESTAMPTZ    NULL,
    closed_at     TIMESTAMPTZ    NULL,
    CONSTRAINT ck_hunt_status CHECK (status IN ('BROUILLON', 'PUBLIEE', 'CLOTUREE')),
    -- Les dates suivent le statut : un brouillon n'a jamais été publié, une chasse clôturée l'a été.
    CONSTRAINT ck_hunt_status_dates CHECK (
        (status = 'BROUILLON' AND published_at IS NULL AND closed_at IS NULL)
        OR (status = 'PUBLIEE' AND published_at IS NOT NULL AND closed_at IS NULL)
        OR (status = 'CLOTUREE' AND published_at IS NOT NULL AND closed_at IS NOT NULL))
);

-- EF-010 : liste des chasses d'un Organisateur, les plus récemment modifiées d'abord
CREATE INDEX ix_hunt_owner ON hunt (owner_id, updated_at DESC);
