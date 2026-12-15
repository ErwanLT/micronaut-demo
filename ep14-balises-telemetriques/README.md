# Épisode 14 : les Balises Télémétriques 📡

![Couverture — Épisode 14 : les Balises Télémétriques](cover.jpg)

> *« Pour savoir si la station allait bien, il fallait lire ses logs. Désormais, elle émet : des mesures que l'on
> peut tracer dans le temps, un bulletin de santé, et le parcours de chaque requête à travers ses modules. »*

Quatorzième module de la Station AOT-1. On repart de l'horloge de mission (ép. 13) et on ajoute l'**observabilité** :
métriques **Micrometer** au format Prometheus, **health checks** (dont un indicateur maison), traces
**OpenTelemetry**, et une stack Prometheus + Jaeger + Grafana en docker compose.

## Concept : les balises

| Élément de la station | Équivalent technique |
|---|---|
| Les compteurs du sas | `station.amarrages{resultat}`, `station.quais.occupes`, `station.quais.capacite` (Micrometer) |
| Le chronomètre de la ronde | `@Timed("station.ronde.sondes")` |
| Le bulletin de santé | `GET /health`, `/health/liveness`, `/health/readiness` (micronaut-management) |
| L'état des boucliers | `BoucliersHealthIndicator`, statut `DEGRADE` si le disjoncteur de l'ép. 8 est ouvert |
| Le relevé pour Prometheus | `GET /prometheus` |
| Le parcours d'une requête | traces OpenTelemetry, exportées en OTLP vers Jaeger |
| Le canal radio (port) | `micronaut.server.port: 8214` |

## Allumer les balises

```bash
docker compose -f ep14-balises-telemetriques/observabilite/compose.yml up -d   # Prometheus, Jaeger, Grafana
./mvnw -pl ep14-balises-telemetriques mn:run
```

| Outil | Adresse |
|---|---|
| Prometheus | http://localhost:9090 (cible `station-aot1`, lue toutes les 15 s sur `host.docker.internal:8214`) |
| Jaeger | http://localhost:16686 (service `station-aot1`) |
| Grafana | http://localhost:3000, tableau de bord « Station AOT-1 : balises télémétriques » (accès anonyme en lecture) |

### La santé

```bash
curl http://localhost:8214/health
```

```json
{"status":"UP"}
```

Les détails sont réservés à un badge valide (`endpoints.health.details-visible: AUTHENTICATED`). Avec le jeton de
Vega, on voit `jdbc`, `diskSpace`, `deadlockedThreads`, `gracefulShutdown`… et `boucliers` :

```json
"boucliers": {"name": "station-aot1", "status": "UP", "details": {"disjoncteur": "CLOSED"}}
```

### Les métriques

Après deux amarrages acceptés et deux refusés :

```bash
curl -s http://localhost:8214/prometheus | grep '^station_'
```

```
station_amarrages_total{resultat="accepte"} 2.0
station_amarrages_total{resultat="refuse"} 2.0
station_quais_capacite 2.0
station_quais_occupes 2.0
```

S'y ajoutent sans une ligne de code les métriques de Micronaut et des bibliothèques : `http_server_requests_seconds`,
`jvm_memory_*`, `hikaricp_connections_*`, les exécuteurs, les caches…

### Une trace

Une requête `GET /baie/releves`, vue dans Jaeger :

```
GET /baie/releves                                 13.6 ms
  GET                                              3.6 ms   (client HTTP de la baie)
    GET /voisinage/sondes/{indicatif}/releve       0.7 ms   (le simulateur de sondes)
  GET                                              3.4 ms
    GET /voisinage/sondes/{indicatif}/releve       0.6 ms
  GET                                              2.7 ms
    GET /voisinage/sondes/{indicatif}/releve       0.4 ms
```

Le contexte de trace voyage dans l'en-tête `traceparent` : le simulateur rattache ses spans à la même trace.

## Les concepts, un par un

### Des métriques métier

```java
this.acceptes = Counter.builder("station.amarrages").tag("resultat", "accepte")
        .description("Demandes d'amarrage, par résultat").register(metriques);
Gauge.builder("station.quais.occupes", this, r -> r.amarrages().size())
        .description("Quais occupés").register(metriques);
Gauge.builder("station.quais.capacite", () -> nombreQuais).description("Quais de la station").register(metriques);
```

Une jauge lit l'état au moment de la collecte : rien à mettre à jour à l'amarrage. Le nom pointé de Micrometer
devient `station_quais_occupes` côté Prometheus, et un compteur reçoit le suffixe `_total`.

**Piège rencontré :** la capacité s'appelait d'abord `station.quais.total`. Côté Prometheus, elle est sortie sous le
nom `station_quais` : `_total` est réservé aux compteurs, et le registre le retire du nom d'une jauge.

La durée des rondes (ép. 13) se mesure par annotation, préparée à la compilation par
`micronaut-micrometer-annotation` :

```java
@Timed(value = "station.ronde.sondes", description = "Durée des rondes des sondes")
void ronde() { ... }
```

### Un indicateur de santé maison

```java
@Singleton
@Readiness
public class BoucliersHealthIndicator extends AbstractHealthIndicator<Map<String, String>> {

    static final HealthStatus DEGRADE = new HealthStatus("DEGRADE", "sondes voisines injoignables", true, 1);

    @Override
    protected Map<String, String> getHealthInformation() {
        CircuitState etat = baie.etatBouclier();
        healthStatus = etat == CircuitState.OPEN ? DEGRADE : HealthStatus.UP;
        return Map.of("disjoncteur", etat.name());
    }
```

Des sondes injoignables ne mettent pas la station hors service : elle sert ses derniers relevés connus (ép. 8). Un
`DOWN` la ferait retirer du trafic par un orchestrateur pour une panne qui n'est pas la sienne. Le statut `DEGRADE`
est donc déclaré **opérationnel** (`true`). Mesuré : avec le disjoncteur ouvert, `boucliers` dit `DEGRADE`, `/health`
répond 200, et le statut global reste `UP`. L'agrégat compare d'abord le drapeau opérationnel
(`HealthStatus.compareTo`) : deux statuts opérationnels sont à égalité, quelle que soit la sévérité.

`@Readiness` range l'indicateur dans `/health/readiness` : il dit si la station est prête à servir, pas si elle
est vivante (`/health/liveness`). Mesuré avec un badge : `/health/readiness` liste `boucliers`, `jdbc`, `diskSpace`,
`gracefulShutdown` et `service` ; `/health/liveness` n'en liste aucun.

### Les endpoints de gestion et la sécurité

```yaml
endpoints:
  health:
    details-visible: AUTHENTICATED
  prometheus:
    sensitive: false
```

`/health` est public, ses détails non. `/prometheus` est ouvert, car Prometheus n'a pas de badge. Hors de la station,
on sert ces endpoints sur un port de gestion non exposé (`endpoints.all.port`) plutôt que de les ouvrir à tous.

### Les traces OpenTelemetry

`micronaut-tracing-opentelemetry-http` trace les requêtes entrantes et sortantes du client HTTP sans annotation.
L'export part en OTLP :

```yaml
otel:
  traces:
    exporter: otlp
  exporter:
    otlp:
      protocol: http/protobuf
      endpoint: http://localhost:4318
```

La ronde des sondes n'a pas de requête d'origine. Sans annotation, chaque appel aux sondes ouvrirait sa propre trace.
`@NewSpan` en fait une seule trace, avec un attribut :

```java
@NewSpan("ronde-des-sondes")
void ronde() {
    ...
    Span.current().setAttribute("station.sondes.au-rapport", sondes);
}
```

Micronaut Tracing 8.3 nomme ce span `RondeDesSondes.ronde#ronde-des-sondes`, et non `ronde-des-sondes` : le premier
test cherchait le mauvais nom.

### Tester sans collecteur

En test, `otel.traces.exporter: none`, et une fabrique de test fournit un `SpanProcessor` vers un
`InMemorySpanExporter` (`opentelemetry-sdk-testing`). Micronaut Tracing branche tout bean `SpanProcessor` sur le SDK
qu'il construit. Les tests lisent ensuite les spans terminés.

## Les tests

| Test | Ce qu'il montre |
|---|---|
| `TelemetrieTest` (6) | santé publique sans détails, détails avec badge (`jdbc`, `boucliers`), liveness et readiness, amarrages comptés par résultat, jauges des quais, `/prometheus` sans badge |
| `TracesTest` (2) | une requête sur la baie : un span serveur, trois spans client, les spans du simulateur dans la même trace ; la ronde ouvre sa propre trace avec l'attribut `station.sondes.au-rapport` |
| `BoucliersSanteTest` (1) | sondes injoignables : `boucliers` en `DEGRADE`, HTTP 200, statut global `UP` |

Contrôles par mutation :

| Mutation | Test qui échoue |
|---|---|
| ne plus compter les refus | `lesAmarragesSontComptes` |
| toujours `UP` dans l'indicateur des boucliers | `desSondesInjoignablesDegradentLaStationSansLaCouper` |
| retirer `@NewSpan` de la ronde | `laRondeOuvreSaPropreTrace` |

## Architecture du module

```
ep14-balises-telemetriques/
├── observabilite/                          (nouveau)
│   ├── compose.yml                         (Prometheus 3.5, Jaeger 2.9, Grafana 12.1)
│   ├── prometheus.yml
│   └── grafana/                            (sources Prometheus et Jaeger, tableau de bord provisionnés)
└── src
    ├── main/java/fr/eletutour/station
    │   ├── telemetrie/BoucliersHealthIndicator   (nouveau)
    │   ├── sas/service/RegistreAmarrage    (+ compteur et jauges)
    │   └── horloge/RondeDesSondes          (+ @NewSpan, @Timed)
    └── test/java/fr/eletutour/station/telemetrie/
        ├── SpansEnMemoire                  (SpanProcessor de test)
        ├── TelemetrieTest, TracesTest, BoucliersSanteTest
```

## Et après ?

La station est complète. L'épisode 15 la compile en un seul binaire avec GraalVM Native Image, ajoute Micronaut AOT,
et mesure ce que le natif apporte vraiment : démarrage, mémoire, et ce qu'il coûte en calcul.
