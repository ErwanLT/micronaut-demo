# Épisode 13 : l'Horloge de Mission ⏱️

![Couverture — Épisode 13 : l'Horloge de Mission](cover.jpg)

> *« Jusqu'ici, la station ne faisait rien qu'on ne lui demande. Désormais, elle a une horloge : elle fait sa ronde,
> elle fait le ménage la nuit, et elle n'oublie pas qu'un vaisseau devait repartir. »*

Treizième module de la Station AOT-1. On repart du contrôle d'accès (ép. 12) et on ajoute des **tâches
planifiées** : `@Scheduled` en `fixedDelay` et en `cron`, et `TaskScheduler` pour une tâche ponctuelle programmée à
la demande.

## Concept : l'horloge de mission

| Élément de la station | Équivalent technique |
|---|---|
| La ronde des sondes | `RondeDesSondes`, `@Scheduled(fixedDelay = "${station.horloge.ronde-sondes}")`, 30 s |
| Le ménage de nuit | `MenageDesJetons`, `@Scheduled(cron = "0 0 3 * * *", zoneId = "UTC")` |
| Le rappel de fin d'escale | `TaskScheduler.schedule(duree, tâche)` à chaque amarrage, annulé au départ |
| Le cadran | `GET /station/horloge` (ouvert à tous) |
| Le canal radio (port) | `micronaut.server.port: 8213` |

## Regarder l'horloge

```bash
./mvnw -pl ep13-horloge-mission mn:run      # Docker requis : PostgreSQL par Test Resources (ép. 9)
```

Les durées se règlent par variable d'environnement. Ici, une ronde toutes les 5 s et une escale de 3 s :

```bash
STATION_HORLOGE_RONDE_SONDES=5s STATION_SAS_DUREE_ESCALE=3s java -jar ep13-horloge-mission/target/ep13-horloge-mission-1.0-SNAPSHOT.jar
```

```bash
curl http://localhost:8213/station/horloge
```

```json
{"rondes":0}
```

Six secondes plus tard :

```json
{"rondes":1,"derniereRonde":{"numero":1,"debut":"2026-12-15T07:28:16.645716Z","dureeMs":141,
 "sondesAuRapport":3,"fil":"scheduled-executor-thread-3"}}
```

Après l'amarrage de `VEG-1042` (avec le jeton de Vega, voir l'ép. 12), le journal de bord :

```
2026-12-15T07:28:21.468917Z fin d'escale de VEG-1042 au quai 1 : départ attendu
2026-12-15T07:28:18.463339Z VEG-1042 (Cargo Vega) amarré au quai 1
```

## Les concepts, un par un

### `fixedDelay` ou `fixedRate`

```java
@Scheduled(fixedDelay = "${station.horloge.ronde-sondes}", initialDelay = "${station.horloge.ronde-sondes}")
void ronde() {
    Instant debut = Instant.now(horloge);
    int sondes = baie.releves().size();
    ...
}
```

`fixedRate` lance une ronde toutes les N secondes, comptées depuis le **début** de la précédente.
`fixedDelay` attend N secondes après la **fin** de la précédente. La différence ne se voit que si une ronde est
lente. Mesuré avec une ronde toutes les 200 ms, et une panne de sondes qui déclenche les relances de l'ép. 8
(ronde de 1 267 ms) :

| Ronde | `fixedDelay` : départ après la fin de la précédente | `fixedRate` : départ après la fin de la précédente |
|---|---|---|
| avant la panne | 202 ms | 188 à 194 ms |
| la ronde lente | 202 ms, durée 1 267 ms | 191 ms, durée 1 267 ms |
| les 6 suivantes | 202 ms | **1 à 2 ms** |

En `fixedRate`, l'exécuteur rattrape les rondes « manquées » : six rondes coup sur coup, puis le rythme reprend. Il
n'y a jamais deux rondes en même temps (une même tâche ne se chevauche pas), mais elles s'empilent. Pour une tâche
qui appelle l'extérieur, `fixedDelay` est le choix sûr.

### Un `cron` à six champs

```java
@Scheduled(cron = "${station.horloge.menage-jetons}", zoneId = "UTC")
void menage() {
    int retires = jetons.purger(Instant.now(horloge).minus(dureeRafraichissement));
    ...
}
```

```yaml
station:
  horloge:
    menage-jetons: "0 0 3 * * *"     # seconde, minute, heure, jour, mois, jour de la semaine
```

Le premier champ est la seconde, contrairement au `cron` Unix. `zoneId = "UTC"` : sans lui, 3 h est l'heure du
fuseau du serveur. Le ménage retire les jetons de rafraîchissement révoqués ou délivrés il y a plus de 30 jours
(`station.acces.duree-rafraichissement`). `ArchivisteDesJetons` refuse aussi un jeton plus vieux que cette durée,
même si le ménage n'est pas encore passé.

### Une tâche programmée à la demande : `TaskScheduler`

Une annotation ne convient pas quand la date dépend d'un événement. À chaque amarrage, le registre programme un
rappel, et l'annule si le vaisseau part avant :

```java
rappels.put(amarrage.immatriculation(), planificateur.schedule(dureeEscale, () -> finDEscale(amarrage)));
...
ScheduledFuture<?> rappel = rappels.remove(immatriculation);
if (rappel != null) {
    rappel.cancel(false);
}
```

Le planificateur est injecté par son nom : `@Named(TaskExecutors.SCHEDULED) TaskScheduler`.

### Sur quel thread ?

Les tâches planifiées tournent sur le pool `scheduled` (`scheduled-executor-thread-N`), pas sur la boucle
d'événements de Netty : la ronde peut faire ses appels HTTP bloquants et le ménage son `DELETE` sans retenir une
seule requête. Ce pool est partagé par toutes les tâches planifiées : une tâche qui bloque longtemps retarde les
autres, d'où l'intérêt de `fixedDelay`.

### Les tests ne doivent pas subir l'horloge

En test, la ronde ferait des appels aux sondes au milieu des tests de la baie, qui comptent ces appels.
`application-test.yml` la règle sur `1h`. `HorlogeMissionTest` la remet à 200 ms, le ménage à chaque seconde
(`* * * * * *`) et l'escale à 300 ms, avec `@Property`. La ronde appelle le simulateur de sondes de la station
elle-même : le test choisit un port libre à l'avance (`TestPropertyProvider`) pour que l'URL des sondes soit connue.

## Les tests

| Test | Ce qu'il montre |
|---|---|
| `HorlogeMissionTest` (4) | la ronde passe toute seule sur le pool `scheduled`, le ménage retire révoqués et expirés (pas un jeton de 29 jours), le rappel de fin d'escale arrive au journal, un départ l'annule |
| `ControleAccesTest` (+1) | un jeton de rafraîchissement de 31 jours est refusé |

Contrôles par mutation :

| Mutation | Test qui échoue |
|---|---|
| retirer `rappel.cancel(false)` | `unDepartAnnuleLeRappelDEscale` |
| retirer la vérification d'expiration | `unJetonDeRafraichissementTropAncienEstRefuse` |
| purger seulement les jetons révoqués | `leMenageRetireLesJetonsRevoquesEtExpires` |

## Architecture du module

```
ep13-horloge-mission/src
├── main
│   ├── java/fr/eletutour/station
│   │   ├── horloge/                        (nouveau)
│   │   │   ├── RondeDesSondes              (@Scheduled fixedDelay)
│   │   │   ├── MenageDesJetons             (@Scheduled cron)
│   │   │   ├── Ronde, EtatHorloge
│   │   │   └── HorlogeController           (/station/horloge)
│   │   ├── sas/service/RegistreAmarrage    (+ TaskScheduler : rappel de fin d'escale)
│   │   ├── acces/                          (+ expiration des jetons de rafraîchissement, purge)
│   │   └── archives/CategorieJournal       (+ MAINTENANCE)
│   └── resources/application.yml           (port 8213, station.horloge.*, duree-escale, duree-rafraichissement)
└── test
    ├── resources/application-test.yml      (ronde à 1h en test)
    └── java/fr/eletutour/station/horloge/HorlogeMissionTest
```

## Et après ?

Pour savoir si la ronde se passe bien, il faut lire les logs. L'épisode 14 installe les balises télémétriques :
métriques Micrometer, health checks, traces OpenTelemetry, et une stack Prometheus, Jaeger et Grafana.
