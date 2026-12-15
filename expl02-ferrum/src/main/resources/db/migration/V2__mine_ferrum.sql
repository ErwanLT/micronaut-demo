-- La mine de Ferrum : chaque filon a une réserve, et le terminal tient le compte de ce qui en est sorti.
CREATE TABLE filon (
    id              BIGSERIAL    PRIMARY KEY,
    nom             VARCHAR(100) NOT NULL UNIQUE,
    minerai         VARCHAR(50)  NOT NULL,
    reserve_tonnes  INTEGER      NOT NULL CHECK (reserve_tonnes > 0),
    extrait_tonnes  INTEGER      NOT NULL DEFAULT 0 CHECK (extrait_tonnes >= 0)
);

INSERT INTO filon (id, nom, minerai, reserve_tonnes, extrait_tonnes) VALUES
    (1, 'Veine Rouille', 'fer', 40, 31),
    (2, 'Gisement Cobalt-7', 'cobalt', 300, 120),
    (3, 'Faille du Basalte', 'nickel', 100000, 0);
SELECT setval('filon_id_seq', 3);
