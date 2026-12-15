-- La bibliothèque d'Orbis : des civilisations disparues et les archives qu'elles ont laissées.
CREATE TABLE civilisation (
    id       BIGSERIAL    PRIMARY KEY,
    nom      VARCHAR(100) NOT NULL UNIQUE,
    galaxie  VARCHAR(100) NOT NULL
);

CREATE TABLE archive (
    id               BIGSERIAL    PRIMARY KEY,
    titre            VARCHAR(200) NOT NULL,
    ere              INTEGER      NOT NULL,
    civilisation_id  BIGINT       NOT NULL REFERENCES civilisation (id)
);

CREATE INDEX idx_archive_civilisation ON archive (civilisation_id);

INSERT INTO civilisation (id, nom, galaxie) VALUES
    (1, 'Les Tisserands', 'Andromède'),
    (2, 'Les Cartographes', 'Triangle'),
    (3, 'Le Chœur de Silice', 'Grand Nuage de Magellan');
SELECT setval('civilisation_id_seq', 3);

INSERT INTO archive (titre, ere, civilisation_id) VALUES
    ('Codex des Marées', 3, 1),
    ('Traité du fil d''étoile', 1, 1),
    ('Carte des vents solaires', 3, 2),
    ('Portulan de la Ceinture', 5, 2),
    ('Hymne au silicium', 3, 3),
    ('Chant de la dernière lune', 6, 3);
