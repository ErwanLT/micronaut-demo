# Exploration 7 : Oracula, la planète des ruines 🏛️

![Couverture — Exploration 7 : Oracula, la planète des ruines](cover.jpg)

> *« Sur Oracula, l'équipage interroge un oracle. Il ne sait rien par lui-même : il lit le journal de bord, quand il
> pense à le lire. »*

Septième exploration de la Station AOT-1. Elle part des archives cryogéniques (**ép. 9**) et y branche un modèle de
langage local avec **Micronaut LangChain4j** et **Ollama** : un service IA déclaratif (`@AiService`), des outils
(`@Tool`) qui lisent le journal de bord, et une erreur typée quand le modèle ne répond pas.

## Concept : l'oracle des ruines

| Élément d'Oracula | Équivalent technique |
|---|---|
| L'oracle | `Oracle`, une interface `@AiService` avec sa consigne `@SystemMessage` |
| Ce que l'oracle peut consulter | `OutilsDesArchives`, deux méthodes `@Tool` sur le journal de l'ép. 9 |
| Le guichet | `OracleController` : `POST /oracle` |
| L'oracle muet | `OracleMuetException`, traduite en **503** `application/problem+json` |
| Le modèle | `qwen2.5:3b` servi par Ollama |
| Le canal radio (port) | `micronaut.server.port: 8307` |

Dépendances ajoutées : `micronaut-langchain4j-core`, `micronaut-langchain4j-ollama`, et le processeur
`micronaut-langchain4j-processor`.

## Lancer l'exploration

Il faut un Ollama avec le modèle, par exemple dans Docker :

```bash
docker run -d --rm --name ollama -p 11434:11434 ollama/ollama
```

```bash
docker exec ollama ollama pull qwen2.5:3b
```

```bash
./mvnw -pl expl07-oracula mn:run
```

```bash
curl -s -H 'Content-Type: application/json' \
  -d '{"question":"Quelles sont les 3 dernières entrées du journal ?"}' localhost:8307/oracle
```

Ailleurs : `LANGCHAIN4J_OLLAMA_BASE_URL` et `LANGCHAIN4J_OLLAMA_CHAT_MODEL_MODEL_NAME`.

## Les concepts, un par un

### Un service IA déclaratif

```java
@AiService(tools = OutilsDesArchives.class)
public interface Oracle {

    @SystemMessage("""
            Tu es l'oracle de la Station AOT-1. ...""")
    String consulter(String question);
}
```

Micronaut LangChain4j fournit l'implémentation, construite sur `AiServices` de LangChain4j avec le `ChatModel`
configuré (`OllamaChatModel`). Les appels HTTP vers Ollama passent par le client HTTP de Micronaut
(`MicronautLangChain4jHttpClient`).

### Des outils sur les archives

```java
@Tool("Les entrées du journal de bord d'une catégorie : ALLUMAGE, AMARRAGE ou EQUIPAGE.")
public List<String> entreesDeLaCategorie(@P("La catégorie, en majuscules.") String categorie) { ... }
```

Le modèle ne touche jamais la base. Il reçoit la description des outils, peut demander l'exécution de l'un d'eux
avec des arguments, et LangChain4j exécute la méthode Java puis lui renvoie le résultat. Une demande hors des
règles (catégorie inconnue, plus de 20 entrées) lève une `DemandeOutilRefuseeException` : LangChain4j renvoie son
message au modèle comme résultat de l'outil, et le journalise en WARN.

**Piège vérifié** : sans `micronaut-langchain4j-processor` dans les processeurs d'annotations, tout compile, mais
les outils ne sont pas enregistrés. Le modèle ne reçoit aucun outil, et un appel d'outil échoue avec :

```
The LLM is trying to execute the 'dernieresEntrees' tool, but no such tool exists. Most likely, it is a hallucination.
```

### La mémoire partagée

**Piège vérifié** : par défaut, Micronaut LangChain4j donne au service une mémoire de conversation de 20 messages
(`langchain4j.chat-memory-store.message-window.max-messages`), **commune à tous les appelants**. La question d'un
membre d'équipage repartait vers le modèle dans la consultation du suivant. L'oracle est sans mémoire :

```yaml
langchain4j:
  chat-memory-store:
    inmemory:
      enabled: false
```

Le test `chaqueConsultationRepartDeZero` échouait avant cette ligne.

### L'oracle muet

Ollama arrêté, injoignable ou trop lent : l'erreur du client HTTP de Micronaut (`HttpClientException`) arrive telle
quelle, sans être enveloppée par LangChain4j. Le contrôleur la traduit en `OracleMuetException`, puis en 503 :

```json
{"type":"https://station-aot1.example/problemes/oracle-muet","title":"Oracle muet","status":503,
 "detail":"l'oracle ne répond pas : Connect Error: Connection refused: localhost/127.0.0.1:1","instance":"/oracle"}
```

L'appel au modèle bloque plusieurs secondes : le contrôleur est en `@ExecuteOn(TaskExecutors.BLOCKING)`.

## Ce que donne un petit modèle local

Essais réels, Ollama 0.14.2 dans Docker, sur le journal de l'ép. 9 plus deux notes de l'équipage sur des ruines.

Avec `qwen2.5:1.5b`, aucun outil n'a été demandé sur trois questions, et le modèle a inventé un capitaine :
« Le capitaine de la Station AOT-1 est Jameson Carter. »

Avec `qwen2.5:3b` (température 0, sans mémoire) :

| Question | Outil demandé | Réponse | Durée |
|---|---|---|---|
| Quelles sont les 3 dernières entrées du journal ? | `dernieresEntrees(3)` | les trois bonnes entrées | 21,9 s |
| Que dit l'équipage dans le journal ? | `dernieresEntrees(5)` | les deux notes, mêlées aux étapes d'allumage | 14,0 s |
| Quel est le nom du capitaine de la station ? | aucun | « pas de données … qui mentionnent le nom du capitaine » | 3,9 s |
| Que disent les archives sur les ruines ? | aucun | « ne contiennent pas de mentions spécifiques à des ruines » : **faux** | 7,0 s |

Le modèle 3b sait appeler un outil et ne pas inventer un nom, mais ne pense pas toujours à consulter les archives,
et n'a jamais utilisé `entreesDeLaCategorie`. Il a aussi laissé passer des débris comme `<nin>` en début de réponse.
Les durées sont celles d'une machine sans GPU dédié à Docker. Un modèle plus gros, ou un modèle hébergé, est
attendu pour un usage réel ; ces mesures ne valent que pour cette configuration.

## Les tests

Les tests n'appellent pas de vrai modèle : `OracleScripte` remplace `OllamaChatModel` (`@Replaces`) et demande
l'outil qu'on lui indique, puis recopie ce que l'outil a rendu. Le reste est réel : le service IA, l'exécution de
l'outil par LangChain4j, PostgreSQL.

- `OracleTest` (6) : l'outil lit les archives, le modèle reçoit la consigne et la description des outils, une
  catégorie inconnue et un nombre hors bornes sont expliqués au modèle, chaque consultation repart de zéro, une
  question vide donne 400.
- `OracleMuetTest` (1) : le vrai `OllamaChatModel`, pointé vers un port fermé, donne un 503 problem+json.

Avec les 67 tests hérités de l'ép. 9, 74 au total. Oracula n'a pas été essayé en image native.

## Architecture du module

```
expl07-oracula/
└── src
    ├── main
    │   ├── java/fr/eletutour/station/oracula/
    │   │   ├── Oracle                       (@AiService)
    │   │   ├── OutilsDesArchives            (@Tool)
    │   │   ├── OracleController, Consultation, Reponse
    │   │   ├── DemandeOutilRefuseeException
    │   │   └── OracleMuetException, OracleMuetHandler, ProblemeOracle
    │   └── resources/application.yml        (port 8307, Ollama, mémoire désactivée)
    └── test/java/fr/eletutour/station/oracula/
        ├── OracleScripte, OracleTest
        └── OracleMuetTest
```

Le reste du module est la station de l'ép. 9, inchangée, sur le port 8307.
