-- Le registre de l'équipage : un badge par membre. Le mot de passe n'est jamais stocké, seulement son empreinte
-- PBKDF2 (voir Empreintes.java). Les rôles sont séparés par des virgules.
CREATE TABLE membre_equipage (
    identifiant VARCHAR(40)  PRIMARY KEY,
    empreinte   VARCHAR(200) NOT NULL,
    roles       VARCHAR(200) NOT NULL
);

-- Deux membres de démonstration. Mots de passe : vega / orbite-basse-1, lyra / anneaux-de-saturne.
INSERT INTO membre_equipage (identifiant, empreinte, roles) VALUES
    ('vega', 'pbkdf2-sha256$600000$43ViC2OSuCjTv/QdgAyTFg==$HjkTWp4x7Xwdo8UaPhlNBrVxij8Xc1O0e3yC32XAVcQ=', 'EQUIPAGE,OFFICIER_DE_QUAI'),
    ('lyra', 'pbkdf2-sha256$600000$RSmX8Y05xU79ZcV+xVR7fA==$4IJ6Ans4yH793NiIBMevCnI/455+qsI5V+XWAUnQsPs=', 'EQUIPAGE');
