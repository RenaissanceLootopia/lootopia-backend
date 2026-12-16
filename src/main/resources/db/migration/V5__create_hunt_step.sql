-- EF-013, EF-014 : étapes d'une chasse, dans l'ordre de validation (RG-09).
CREATE TABLE hunt_step (
    -- Identifiant stable, indépendant de la position : les futures tentatives (lot L3) s'y rattacheront
    -- sans qu'un réordonnancement les casse.
    id               UUID          PRIMARY KEY,
    hunt_id          UUID          NOT NULL REFERENCES hunt (id) ON DELETE CASCADE,
    -- RG-09 : positions continues à partir de 1, la dernière est l'objectif final (RG-05)
    position         INTEGER       NOT NULL,
    -- RG-26 : longueurs maximales, aussi contrôlées par l'API. En brouillon, seul le titre est obligatoire.
    title            VARCHAR(100)  NOT NULL,
    hint             VARCHAR(500)  NULL,
    type             VARCHAR(20)   NULL,
    -- RG-10 : enregistrée telle que saisie, la normalisation se fera à la comparaison
    expected_answer  VARCHAR(100)  NULL,
    -- RG-26 : 20 étapes au plus par chasse
    CONSTRAINT ck_hunt_step_position CHECK (position BETWEEN 1 AND 20),
    -- RG-19
    CONSTRAINT ck_hunt_step_type CHECK (type IN ('ENIGME', 'CODE_LIEU')),
    -- Vérifiée en fin de transaction : supprimer ou réordonner décale plusieurs positions à la fois.
    CONSTRAINT uq_hunt_step_position UNIQUE (hunt_id, position) DEFERRABLE INITIALLY DEFERRED
);
