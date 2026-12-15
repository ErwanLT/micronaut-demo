# Contribuer à micronaut-demo

Merci de vouloir contribuer. Ce dépôt est une série pédagogique : chaque module est **autonome** et lisible seul. Les
règles ci-dessous servent à préserver cette propriété.

## Avant de commencer

- **Java 25** et Docker (pour les modules qui utilisent Test Resources : PostgreSQL/MongoDB/Kafka).
- Construire un module : `./mvnw -pl <module> clean verify`
- Lancer un module HTTP : `./mvnw -pl <module> mn:run`
- Les modules sans serveur HTTP : `ep01-noyau-central`, `ep02-tableau-de-bord`, `ep03-circuits-derivation`,
  `expl06-rubra`.

## La règle importante : la dérive du code hérité

Chaque épisode reprend le code de l'épisode précédent, et chaque exploration part d'un épisode du tronc. Le code est
**copié volontairement** (pas de module partagé) pour qu'un lecteur puisse ouvrir un module sans contexte.

Conséquence : **un correctif dans un fichier hérité doit être recopié dans tous les modules qui en descendent**.

La CI vérifie cela avec `scripts/derive.sh` :

```bash
# voir les écarts par rapport au module source
scripts/derive.sh

# après une modification volontaire d'un fichier hérité, régénérer la liste des écarts acceptés
scripts/derive.sh --accepter
```

`derive-acceptee.tsv` liste les écarts voulus (avec l'empreinte du diff et une raison). Si vous modifiez un fichier
hérité :

1. répercutez la modification dans les modules descendants concernés ;
2. ou, si l'écart est volontaire, lancez `scripts/derive.sh --accepter` puis **éditez la raison** des nouvelles lignes
   (`À DOCUMENTER` est refusé par le contrôle).

Ne touchez pas à `scripts/derive-acceptee.tsv` à la main pour faire passer la CI : la raison doit décrire l'intention.

## Conventions

- **Un module = un concept** (ou un petit groupe cohérent). Gardez les modules focalisés.
- **Nommage** : épisodes `epNN-…` (tronc linéaire), explorations `explNN-…` (bifurcation depuis un épisode indiqué dans
  le README racine).
- **Code** : rester cohérent avec le style existant (packages `fr.eletutour.station.*`, noms français, records/DTO,
  gestion d'erreurs typée `problem+json`). Pas de réflexion/runtime magique si le concept peut être résolu à la
  compilation (c'est le propos de la série).
- **Tests** : tout nouveau comportement doit être couvert. Les tests doivent passer en `clean verify` sur le module
  (`-am` construit les dépendances si besoin).
- **Dépendances/versions** : privilégier les versions gérées par la BOM du parent (`micronaut-parent`). N'ajoutez une
  version explicite que si nécessaire, et justifiez-la dans la PR.
- **Documentation** : mettez à jour le `README.md` du module concerné, et le tableau du README racine si vous ajoutez un
  module ou changez son sujet/port.

## Ajouter un module

1. Créez le répertoire `epNN-…` ou `explNN-…` en partant du module source (copie), puis appliquez vos changements.
2. Ajoutez le module dans le `<modules>` du `pom.xml` racine (la CI le prendra automatiquement).
3. Déclarez son port dans `application.yml` (convention : `82NN` station, `83NN` exploration) et documentez-le dans le
   README racine.
4. Pour une exploration, ajoutez le cas dans `source_exploration()` de `scripts/derive.sh`.
5. Vérifiez : `./mvnw -pl <nouveau-module> clean verify` et `scripts/derive.sh`.

## Pull requests

- Une PR = un sujet (correction, un module, une amélioration précise).
- Décrivez le *pourquoi* et le module impacté. Si vous touchez un fichier hérité, indiquez comment la dérive a été
  traitée.
- La CI doit être verte (build JVM de chaque module + contrôle de dérive).

## Signaler un problème

Ouvrez une issue en précisant le module, le comportement observé/attendu, et la commande exécutée (ainsi que la version
de Java / OS si pertinent). Pour une question d'usage Micronaut générale, la [documentation Micronaut](https://docs.micronaut.io)
et le dépôt [micronaut-projects/micronaut-core](https://github.com/micronaut-projects/micronaut-core) sont de meilleures
références ; ce dépôt-ci illustre des cas concrets autour de la série.
