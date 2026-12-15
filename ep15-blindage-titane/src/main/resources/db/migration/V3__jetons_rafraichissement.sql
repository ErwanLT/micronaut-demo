-- Les jetons de rafraîchissement délivrés par /login. On n'en garde que l'empreinte SHA-256 : une fuite de la table
-- ne donne aucun jeton utilisable. « revoque » passe à vrai quand le membre rend son badge.
CREATE TABLE jeton_rafraichissement (
    empreinte   VARCHAR(64)  PRIMARY KEY,
    identifiant VARCHAR(40)  NOT NULL REFERENCES membre_equipage (identifiant),
    revoque     BOOLEAN      NOT NULL DEFAULT FALSE,
    cree_le     TIMESTAMPTZ  NOT NULL
);

CREATE INDEX jeton_rafraichissement_identifiant ON jeton_rafraichissement (identifiant);
