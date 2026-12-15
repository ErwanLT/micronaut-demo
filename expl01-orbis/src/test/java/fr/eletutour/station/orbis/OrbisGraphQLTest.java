package fr.eletutour.station.orbis;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * La bibliothèque d'Orbis interrogée en GraphQL, contre PostgreSQL (Test Resources).
 * <p>
 * Les requêtes SQL sont comptées en écoutant le logger {@code io.micronaut.data.query}, où Micronaut Data écrit
 * chaque requête qu'il exécute.
 */
@MicronautTest(transactional = false)
class OrbisGraphQLTest {

    @Inject
    @Client("/")
    HttpClient client;

    private final Logger requetes = (Logger) LoggerFactory.getLogger("io.micronaut.data.query");
    private final ListAppender<ILoggingEvent> sql = new ListAppender<>();

    @BeforeEach
    void ecouterLeSql() {
        sql.start();
        requetes.addAppender(sql);
        requetes.setLevel(Level.DEBUG);
    }

    @AfterEach
    void arreterDEcouter() {
        requetes.detachAppender(sql);
        requetes.setLevel(null);
    }

    @Test
    void lesArchivesArriventAvecLeurCivilisation() {
        Map<String, Object> reponse = graphql("{ archives(ere: 3) { titre civilisation { nom galaxie } } }");

        List<Map<String, Object>> archives = donnees(reponse, "archives");
        assertTrue(archives.stream().anyMatch(a -> a.get("titre").equals("Codex des Marées")
                && ((Map<?, ?>) a.get("civilisation")).get("nom").equals("Les Tisserands")), archives.toString());
        assertTrue(archives.stream().allMatch(a -> ((Map<?, ?>) a.get("civilisation")).get("galaxie") != null));
    }

    @Test
    void leClientNeRecoitQueLesChampsDemandes() {
        Map<String, Object> reponse = graphql("{ archives(ere: 3) { titre } }");

        List<Map<String, Object>> archives = donnees(reponse, "archives");
        assertEquals(List.of("titre"), List.copyOf(archives.getFirst().keySet()));
    }

    @Test
    void lesCivilisationsSontChargeesEnUneSeuleRequete() {
        graphql("{ archives { titre civilisation { nom } } }");

        List<String> executees = requetesSql();
        assertEquals(2, executees.size(), "une requête pour les archives, une seule pour leurs civilisations : "
                + executees);
        assertTrue(executees.get(1).contains(" IN ("), executees.get(1));
    }

    @Test
    void lesArchivesDeChaqueCivilisationSontChargeesEnLot() {
        Map<String, Object> reponse = graphql("{ civilisations { nom archives { titre } } }");

        List<Map<String, Object>> civilisations = donnees(reponse, "civilisations");
        assertTrue(civilisations.size() >= 3, civilisations.toString());
        assertEquals(2, requetesSql().size(), requetesSql().toString());
    }

    @Test
    void laBaseNEstJamaisInterrogeeDepuisLaBoucleNetty() {
        graphql("{ civilisations { nom archives { titre civilisation { nom } } } }");
        graphql("mutation { deposerArchive(titre: \"Fil rouge\", ere: 2, civilisationId: 1) { id } }");

        List<String> fils = sql.list.stream().map(ILoggingEvent::getThreadName).distinct().toList();
        assertTrue(fils.stream().noneMatch(f -> f.contains("eventLoop")), "fils des requêtes SQL : " + fils);
    }

    @Test
    void uneArchiveDeposeeEstRelueAvecSaCivilisation() {
        Map<String, Object> reponse = graphql("""
                mutation { deposerArchive(titre: "Atlas des courants", ere: 7, civilisationId: 2) {
                  id titre ere civilisation { nom } } }""");

        Map<String, Object> archive = donnees(reponse, "deposerArchive");
        assertNotNull(archive.get("id"));
        assertEquals(7, archive.get("ere"));
        assertEquals("Les Cartographes", ((Map<?, ?>) archive.get("civilisation")).get("nom"));
    }

    @Test
    void uneCivilisationInconnueEstUneErreurTypee() {
        Map<String, Object> reponse = graphql("""
                mutation { deposerArchive(titre: "Faux", ere: 1, civilisationId: 999) { id } }""");

        Map<String, Object> erreur = premiereErreur(reponse);
        assertEquals("CIVILISATION_INCONNUE", ((Map<?, ?>) erreur.get("extensions")).get("classification"));
        assertEquals("aucune civilisation 999 dans les archives d'Orbis", erreur.get("message"));
        assertEquals(List.of("deposerArchive"), erreur.get("path"));
        assertNull(((Map<?, ?>) reponse.get("data")).get("deposerArchive"));
    }

    @Test
    void unIdentifiantIllisibleEstUneCivilisationInconnue() {
        Map<String, Object> reponse = graphql("""
                mutation { deposerArchive(titre: "Faux", ere: 1, civilisationId: "abc") { id } }""");

        Map<String, Object> erreur = premiereErreur(reponse);
        assertEquals("CIVILISATION_INCONNUE", ((Map<?, ?>) erreur.get("extensions")).get("classification"));
        assertEquals("aucune civilisation abc dans les archives d'Orbis", erreur.get("message"));
    }

    @Test
    void unTitreVideEstUneErreurTypee() {
        Map<String, Object> reponse = graphql("""
                mutation { deposerArchive(titre: "  ", ere: 1, civilisationId: 1) { id } }""");

        assertEquals("TITRE_VIDE", ((Map<?, ?>) premiereErreur(reponse).get("extensions")).get("classification"));
    }

    @Test
    void unChampInconnuEstRefuseSansToucherLaBase() {
        Map<String, Object> reponse = graphql("{ archives { auteur } }");

        Map<String, Object> erreur = premiereErreur(reponse);
        assertEquals("ValidationError", ((Map<?, ?>) erreur.get("extensions")).get("classification"));
        assertNull(reponse.get("data"));
        assertTrue(requetesSql().isEmpty(), requetesSql().toString());
    }

    private Map<String, Object> graphql(String requete) {
        return client.toBlocking().retrieve(HttpRequest.POST("/graphql", Map.of("query", requete)),
                Argument.mapOf(String.class, Object.class));
    }

    @SuppressWarnings("unchecked")
    private static <T> T donnees(Map<String, Object> reponse, String champ) {
        assertNull(reponse.get("errors"), () -> String.valueOf(reponse.get("errors")));
        return (T) ((Map<String, Object>) reponse.get("data")).get(champ);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> premiereErreur(Map<String, Object> reponse) {
        List<Map<String, Object>> erreurs = (List<Map<String, Object>>) reponse.get("errors");
        assertNotNull(erreurs, "une erreur était attendue : " + reponse);
        return erreurs.getFirst();
    }

    private List<String> requetesSql() {
        return sql.list.stream().map(ILoggingEvent::getFormattedMessage)
                .filter(m -> m.contains("SELECT") || m.contains("INSERT")).toList();
    }
}
