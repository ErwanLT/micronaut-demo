# Exploration 5 : Écho, la lune relais 📡

![Couverture — Exploration 5 : Écho, la lune relais](cover.jpg)

> *« La station ne peut pas attendre qu'Écho réponde. Elle confie sa transmission au relais et reprend son travail.
> Écho archivera, même deux fois le même message, même un message brouillé. »*

Cinquième exploration de la Station AOT-1. Elle part des archives cryogéniques (**ép. 9**) et confie des
transmissions à **Kafka** avec **Micronaut Kafka** : un producteur déclaratif (`@KafkaClient`), un consommateur
(`@KafkaListener`) qui archive en PostgreSQL sans doublon, des reprises sur erreur par topics dédiés et une file de
quarantaine pour les messages illisibles. **Test Resources** démarre Kafka et PostgreSQL pour les tests.

## Concept : le relais

| Élément d'Écho | Équivalent technique |
|---|---|
| Une transmission | `Transmission` (identifiant, émetteur, contenu), en JSON dans le topic `transmissions` |
| L'émetteur de la station | `EmetteurStation`, une interface `@KafkaClient` |
| Le guichet | `TransmissionsController` : `POST /echo/transmissions` répond **202 Accepted** |
| Le récepteur d'Écho | `RecepteurEcho`, un `@KafkaListener` |
| Le registre d'Écho | `TransmissionsRecues` : `INSERT ... ON CONFLICT (id) DO NOTHING` |
| Les reprises | topics `transmissions.reprise-1` (200 ms) et `transmissions.reprise-2` (500 ms) |
| La quarantaine | topic `transmissions.quarantaine` |
| Le canal radio (port) | `micronaut.server.port: 8305` |

Dépendance ajoutée : `micronaut-kafka`.

## Lancer l'exploration

Docker doit tourner : Test Resources démarre Kafka et PostgreSQL.

```bash
./mvnw -pl expl05-echo mn:run
```

```bash
curl -s -H 'Content-Type: application/json' \
  -d '{"emetteur":"AOT-1","contenu":"Relevé orbital 42"}' localhost:8305/echo/transmissions
```

La réponse est un 202 avec l'identifiant de la transmission ; `GET /echo/transmissions/{id}` la relit une fois
archivée par Écho (404 avant).

## Les concepts, un par un

### Publier sans attendre de réponse

`EmetteurStation` est une interface : Micronaut Kafka génère le producteur à la compilation, comme le client HTTP
de l'ép. 7. La méthode rend la main quand Kafka a reçu le message, pas quand Écho l'a traité. Le contrôleur répond
donc **202 Accepted** : « reçu, traitement à venir ».

La clé du message est l'émetteur (`@KafkaKey`) : toutes les transmissions d'un même émetteur vont dans la même
partition et sont lues dans l'ordre d'envoi.

### Au moins une fois, donc idempotent

Kafka garantit qu'un message est livré **au moins une fois** : après une panne ou un rééquilibrage, il peut l'être
deux fois. Le récepteur archive avec une requête qui ignore un identifiant déjà connu :

```sql
INSERT INTO transmission_recue (id, emetteur, contenu, emise_le, recue_le)
VALUES (:id, :emetteur, :contenu, :emiseLe, :recueLe)
ON CONFLICT (id) DO NOTHING
```

L'identifiant est choisi par l'émetteur, pas par la base : c'est lui qui permet de reconnaître un doublon.

### Reprises et quarantaine

```java
@KafkaListener(groupId = "echo", offsetReset = OffsetReset.EARLIEST, errorStrategy = @ErrorStrategy(
        value = ErrorStrategyValue.RETRY_TOPIC_ON_ERROR,
        retryTopicSuffixes = {".reprise-1", ".reprise-2"}, retryTopicDelays = {"200ms", "500ms"},
        dlq = "transmissions.quarantaine"))
```

Un message en échec est republié dans `transmissions.reprise-1`, relu 200 ms plus tard, puis dans
`transmissions.reprise-2` (500 ms), puis publié dans `transmissions.quarantaine`. Pendant ce temps, la partition
principale continue d'avancer : un message brouillé ne bloque pas les suivants. Le message en quarantaine porte des
en-têtes posés par Micronaut Kafka :

```
micronaut-kafka-exception-class   = fr.eletutour.station.echo.TransmissionBrouilleeException
micronaut-kafka-exception-message = transmission d94d785c-… de SONDE-9 brouillée
micronaut-kafka-original-topic    = transmissions
micronaut-kafka-original-partition = 0
micronaut-kafka-original-offset   = 0
```

**Piège vérifié** : `@ErrorStrategy` accepte `dlq` avec toutes les stratégies, mais Micronaut Kafka 6.2.0 ne publie
dans la file de quarantaine qu'avec `LOG_AND_RESUME_AT_NEXT_RECORD` et les stratégies à topics de reprise. Avec
`RETRY_ON_ERROR, retryCount = 2, dlq = "..."`, les trois essais ont lieu, puis le message est seulement journalisé
par `KafkaListenerExceptionHandler`, et `dlq` est ignoré sans avertissement.

## Les tests

`RelaisEchoTest` (3 tests), contre Kafka et PostgreSQL :

- une transmission postée en HTTP (202) finit archivée ;
- une transmission livrée deux fois n'est archivée qu'une fois, et la seconde livraison ne part pas en quarantaine ;
- une transmission brouillée est lue trois fois puis publiée en quarantaine, avec ses en-têtes.

Un `@KafkaListener` de test écoute la quarantaine. Vérifié par mutation : sans `ON CONFLICT`, la seconde livraison
échoue et finit en quarantaine, et le test du doublon échoue. Avec les 67 tests hérités de l'ép. 9, 70 au total.

Écho n'a pas été essayé en image native.

## Architecture du module

```
expl05-echo/
└── src
    ├── main
    │   ├── java/fr/eletutour/station/echo/
    │   │   ├── Transmission, DemandeTransmission
    │   │   ├── EmetteurStation                 (@KafkaClient)
    │   │   ├── TransmissionsController         (202 Accepted)
    │   │   ├── RecepteurEcho                   (@KafkaListener, reprises, quarantaine)
    │   │   ├── TransmissionRecue, TransmissionsRecues
    │   │   └── TransmissionBrouilleeException
    │   └── resources/db/migration/V2__transmissions_echo.sql
    └── test/java/fr/eletutour/station/echo/RelaisEchoTest
```

Le reste du module est la station de l'ép. 9, inchangée, sur le port 8305.
