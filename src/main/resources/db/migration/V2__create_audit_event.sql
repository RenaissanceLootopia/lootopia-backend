-- EF-030, RG-17 : journal des événements sensibles. Jamais de mot de passe, jeton, e-mail saisi ni adresse IP.
CREATE TABLE audit_event (
    id           BIGSERIAL     PRIMARY KEY,
    type         VARCHAR(40)   NOT NULL,
    occurred_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- Vide pour un e-mail inconnu, et remis à vide quand le compte est supprimé.
    user_id      UUID          NULL REFERENCES users (id) ON DELETE SET NULL,
    detail       VARCHAR(500)  NULL,
    CONSTRAINT ck_audit_event_type CHECK (type IN (
        'LOGIN_SUCCESS', 'LOGIN_FAILURE', 'LOGIN_LOCKED', 'ACCESS_DENIED',
        'HUNT_CREATED', 'HUNT_PUBLISHED', 'HUNT_CLOSED', 'HUNT_COMPLETED',
        'ACCOUNT_DELETED'))
);

-- EF-031 : purge des événements de plus de 6 mois
CREATE INDEX ix_audit_event_occurred_at ON audit_event (occurred_at);
-- RG-23 : comptage des échecs de connexion récents d'un compte
CREATE INDEX ix_audit_event_user ON audit_event (user_id, occurred_at DESC);
