-- Les archives cryogéniques : le journal de bord de la station.
CREATE TABLE journal_de_bord (
    id          BIGSERIAL    PRIMARY KEY,
    horodatage  TIMESTAMPTZ  NOT NULL,
    categorie   VARCHAR(20)  NOT NULL,
    message     VARCHAR(500) NOT NULL
);

CREATE INDEX idx_journal_categorie_horodatage ON journal_de_bord (categorie, horodatage DESC);
