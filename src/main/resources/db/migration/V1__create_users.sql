CREATE TABLE users (
    id                 UUID          PRIMARY KEY,
    email              VARCHAR(254)  NOT NULL,
    pseudo             VARCHAR(20)   NOT NULL,
    password_hash      VARCHAR(100)  NOT NULL,
    role               VARCHAR(20)   NOT NULL,
    terms_accepted_at  TIMESTAMPTZ   NOT NULL,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- RG-03 : un seul rôle par compte
    CONSTRAINT ck_users_role   CHECK (role IN ('JOUEUR', 'ORGANISATEUR')),
    CONSTRAINT ck_users_pseudo CHECK (pseudo ~ '^[A-Za-z0-9_-]{3,20}$'),
    -- RG-01 : l'e-mail est toujours enregistré en minuscules, l'index unique suffit donc à ignorer la casse
    CONSTRAINT ck_users_email_lowercase CHECK (email = lower(email))
);

CREATE UNIQUE INDEX ux_users_email ON users (email);
-- RG-01 : le pseudo garde la casse saisie pour l'affichage mais reste unique sans en tenir compte
CREATE UNIQUE INDEX ux_users_pseudo ON users (lower(pseudo));
