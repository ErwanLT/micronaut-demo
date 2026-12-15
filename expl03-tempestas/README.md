# Exploration 3 : Tempestas, la planète des orages ⛈️

![Couverture — Exploration 3 : Tempestas, la planète des orages](cover.jpg)

> *« Sur Tempestas, la liaison coupe toutes les dix minutes. La vigie ne doit perdre aucun bulletin, et les
> pilotes doivent pouvoir se parler entre deux éclairs. »*

Troisième exploration de la Station AOT-1. Elle part du sas d'amarrage (**ép. 4**), le premier épisode avec un
serveur HTTP, et ouvre deux canaux temps réel :

- les **bulletins de tempête** en **Server-Sent Events** : le serveur écrit dans une connexion qui reste ouverte,
  et un client qui revient après une coupure reprend là où il s'était arrêté (`Last-Event-ID`) ;
- la **radio des pilotes** en **WebSocket** : une connexion dans les deux sens, un canal par fréquence.

## Concept : la vigie et la radio

| Élément de Tempestas | Équivalent technique |
|---|---|
| Un bulletin | `Bulletin` : numéro, vent, alerte (`CALME`, `COUP DE VENT`, `TEMPÊTE`) |
| La vigie météo | `VigieMeteo` : numérote et diffuse, garde les 50 derniers bulletins (`Sinks.many().replay()`) |
| Le haut-parleur | `BulletinsController` : `GET /tempete/bulletins` en `text/event-stream`, `POST` pour émettre |
| La radio | `RadioDesPilotes` : `@ServerWebSocket("/radio/{canal}/{indicatif}")` |
| Le canal radio (port) | `micronaut.server.port: 8303` |

Dépendances ajoutées : `micronaut-websocket` et `micronaut-reactor`.

## Lancer l'exploration

```bash
./mvnw -pl expl03-tempestas mn:run
```

S'abonner aux bulletins, puis en émettre un depuis un autre terminal :

```bash
curl -N localhost:8303/tempete/bulletins
```

```bash
curl -H 'Content-Type: application/json' -d '{"ventKmh":230}' localhost:8303/tempete/bulletins
```

Ce que reçoit l'abonné :

```
event: veille
data: {"dernierBulletin":2}

id: 3
event: bulletin
data: {"numero":3,"ventKmh":230,"alerte":"TEMPÊTE","emisLe":"2026-12-15T10:52:22.412567Z"}
```

## Les concepts, un par un

### Server-Sent Events

Le contrôleur rend un `Publisher<Event<...>>` et produit `text/event-stream`. Micronaut écrit chaque élément dans
la réponse dès qu'il arrive, sans fermer la connexion. `Event.of(...)` donne un nom (`event:`) et un identifiant
(`id:`) à chaque événement.

Chaque connexion commence par un événement `veille`, qui dit quel était le dernier bulletin émis à l'arrivée du
client. Il sert aussi de signal : quand il arrive, l'abonnement est en place côté serveur. Les tests l'attendent
avant d'émettre.

### Reprendre après une coupure

Le numéro du bulletin est son identifiant SSE. Un navigateur (`EventSource`) qui perd la connexion se reconnecte
seul et renvoie l'identifiant du dernier événement reçu dans l'en-tête `Last-Event-ID`. La vigie lui renvoie
alors ce qu'il a manqué, puis le direct :

```bash
curl -N -H "Last-Event-ID: 1" localhost:8303/tempete/bulletins
```

```
event: veille
data: {"dernierBulletin":3}

id: 2
event: bulletin
data: {"numero":2, ...}

id: 3
event: bulletin
data: {"numero":3, ...}
```

La vigie s'appuie sur un `Sinks.many().replay().limit(50)` de Reactor : chaque nouvel abonné reçoit les 50 derniers
bulletins, que le flux filtre selon le numéro reçu. Un client absent pendant plus de 50 bulletins perd les plus
anciens : la mémoire est bornée.

### WebSocket

`@ServerWebSocket("/radio/{canal}/{indicatif}")` déclare le point d'entrée ; `@OnOpen`, `@OnMessage` et `@OnClose`
reçoivent les variables du chemin comme des paramètres. `WebSocketBroadcaster.broadcast(message, type, filtre)`
envoie à toutes les sessions qui passent le filtre : ici, celles du même canal.

```json
{"de":"LYRA","texte":"Grêle au cap 270, je descends","type":"message"}
```

Les méthodes WebSocket tournent sur la boucle d'événements de Netty (vérifié : `default-eventLoopGroup-2-6`).
Elles ne font que diffuser ; un accès à une base devrait partir sur le pool `blocking`.

### SSE ou WebSocket ?

SSE va dans un seul sens, passe par du HTTP ordinaire et gère la reprise dans le protocole. WebSocket va dans les
deux sens, mais la reprise après coupure est à inventer. Les bulletins sont diffusés, la radio est une
conversation : chacun a son outil.

## Les tests

- `BulletinsTempeteTest` (5 tests) : `SseClient` de Micronaut. Réception d'un bulletin après la `veille`, reprise
  avec `Last-Event-ID`, contenu de la `veille`, type `text/event-stream` (lu avec `StreamingHttpClient`, le flux ne
  finissant jamais), refus d'un vent négatif (400).
- `RadioDesPilotesTest` (3 tests) : des postes `@ClientWebSocket`. Un message arrive aux autres pilotes du canal,
  un autre canal n'entend rien, un départ est annoncé.

Vérifié par mutation : sans le filtre `Last-Event-ID`, le test de reprise échoue ; sans le filtre de canal, le test
d'isolation échoue. Avec les 27 tests hérités de l'ép. 4, 35 au total.

Tempestas n'a pas été essayé en image native.

## Architecture du module

```
expl03-tempestas/
└── src
    ├── main/java/fr/eletutour/station/tempestas/
    │   ├── Bulletin, ReleveVent, Veille     (records @Serdeable)
    │   ├── VigieMeteo                      (Sinks.many().replay().limit(50))
    │   ├── BulletinsController             (SSE)
    │   ├── MessageRadio
    │   └── RadioDesPilotes                 (@ServerWebSocket)
    └── test/java/fr/eletutour/station/tempestas/
        ├── BulletinsTempeteTest
        └── RadioDesPilotesTest
```

Le reste du module est la station de l'ép. 4, inchangée, sur le port 8303.
