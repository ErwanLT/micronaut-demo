-- Les transmissions relayées par Écho. L'identifiant vient de l'émetteur : c'est lui qui rend l'archivage
-- idempotent, puisque Kafka peut livrer deux fois le même message.
CREATE TABLE transmission_recue (
    id        UUID         PRIMARY KEY,
    emetteur  VARCHAR(50)  NOT NULL,
    contenu   VARCHAR(500) NOT NULL,
    emise_le  TIMESTAMPTZ  NOT NULL,
    recue_le  TIMESTAMPTZ  NOT NULL
);
