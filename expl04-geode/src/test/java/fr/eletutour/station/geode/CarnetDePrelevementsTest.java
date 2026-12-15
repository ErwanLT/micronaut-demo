package fr.eletutour.station.geode;

import com.mongodb.client.MongoClient;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.mongodb.client.model.Filters.eq;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le carnet de prélèvements de Géode, contre un vrai MongoDB démarré dans Docker par Test Resources.
 * Chaque test prend des codes d'échantillon uniques : la base est partagée par tous les tests du module.
 */
@MicronautTest
class CarnetDePrelevementsTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    MongoClient mongo;

    @Test
    void unEchantillonDeposeSeRelit() {
        Echantillon roche = deposer(roche(code("R"), "Cratère Nord", 2.9, 6));

        Echantillon relu = client.toBlocking().retrieve("/geode/echantillons/" + roche.id(), Echantillon.class);

        assertEquals(roche, relu);
        assertEquals(2, relu.mesures().size());
    }

    @Test
    void leDocumentRangeSiteEtMesuresDansLEchantillon() {
        String code = code("R");
        deposer(roche(code, "Cratère Nord", 3.4, 7));

        Document brut = mongo.getDatabase("geode").getCollection("echantillons").find(eq("code", code)).first();

        assertNotNull(brut);
        assertInstanceOf(ObjectId.class, brut.get("_id"), "l'identifiant est un ObjectId généré par MongoDB");
        assertEquals("Cratère Nord", brut.get("site", Document.class).getString("secteur"));
        List<Document> mesures = brut.getList("mesures", Document.class);
        assertEquals("densite", mesures.getFirst().getString("grandeur"));
        assertEquals("ROCHE", brut.getString("type"));
    }

    @Test
    void desEchantillonsDifferentsVontDansLaMemeCollection() {
        Echantillon glace = deposer(new Echantillon(null, code("G"), TypeEchantillon.GLACE, Instant.now(),
                new Site("Pôle Sud", 120), List.of(new Mesure("temperature", -183, "°C"),
                new Mesure("salinite", 3.5, "g/L"))));
        Echantillon gaz = deposer(new Echantillon(null, code("Z"), TypeEchantillon.GAZ, Instant.now(),
                new Site("Geyser 4", 0), List.of(new Mesure("pression", 2.1, "bar"))));

        assertEquals(2, glace.mesures().size());
        assertEquals("pression", gaz.mesures().getFirst().grandeur());
        assertEquals(1, mongo.getDatabase("geode").getCollection("echantillons")
                .countDocuments(eq("code", gaz.code())));
    }

    @Test
    void uneRequeteDeriveeFiltreParType() {
        Echantillon gaz = deposer(new Echantillon(null, code("Z"), TypeEchantillon.GAZ, Instant.now(),
                new Site("Geyser 7", 0), List.of(new Mesure("pression", 1.2, "bar"))));

        List<Echantillon> gazs = liste("/geode/echantillons?type=GAZ");

        assertTrue(gazs.stream().allMatch(e -> e.type() == TypeEchantillon.GAZ));
        assertTrue(gazs.stream().anyMatch(e -> e.code().equals(gaz.code())));
    }

    @Test
    void uneRequeteDeriveeDescendDansLeSousDocument() {
        String secteur = "Faille " + UUID.randomUUID();
        Echantillon roche = deposer(roche(code("R"), secteur, 2.5, 5));

        List<Echantillon> trouves = liste("/geode/echantillons?secteur=" + secteur.replace(" ", "%20"));

        assertEquals(List.of(roche.code()), trouves.stream().map(Echantillon::code).toList());
    }

    @Test
    void leSeuilPorteSurUneMemeMesure() {
        String secteur = "Dôme " + UUID.randomUUID();
        Echantillon dense = deposer(roche(code("R"), secteur, 4.2, 2));
        // Densité faible, dureté élevée : sans $elemMatch, « une valeur ≥ 3 » et « une mesure densite » seraient
        // vrais sur deux mesures différentes, et cette roche sortirait à tort.
        Echantillon leger = deposer(roche(code("R"), secteur, 1.1, 8));

        List<String> denses = liste("/geode/echantillons/seuil?grandeur=densite&min=3").stream()
                .map(Echantillon::code).toList();

        assertTrue(denses.contains(dense.code()), denses.toString());
        assertTrue(!denses.contains(leger.code()), denses.toString());
    }

    @Test
    void unCodeEnDoubleEstRefuse() {
        String code = code("R");
        deposer(roche(code, "Cratère Est", 2.0, 3));

        HttpClientResponseException refus = assertThrows(HttpClientResponseException.class,
                () -> deposer(roche(code, "Cratère Est", 2.0, 3)));

        assertEquals(HttpStatus.CONFLICT, refus.getStatus());
        assertTrue(refus.getResponse().getBody(String.class).orElseThrow()
                .contains("l'échantillon " + code + " est déjà au carnet"));
    }

    @Test
    void unEchantillonInconnuRendUn404() {
        HttpClientResponseException refus = assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().exchange("/geode/echantillons/" + new ObjectId().toHexString()));

        assertEquals(HttpStatus.NOT_FOUND, refus.getStatus());
    }

    private Echantillon deposer(Echantillon echantillon) {
        HttpResponse<Echantillon> reponse = client.toBlocking()
                .exchange(HttpRequest.POST("/geode/echantillons", echantillon), Echantillon.class);
        assertEquals(HttpStatus.CREATED, reponse.status());
        return reponse.body();
    }

    private List<Echantillon> liste(String uri) {
        return client.toBlocking().retrieve(HttpRequest.GET(uri), Argument.listOf(Echantillon.class));
    }

    private static Echantillon roche(String code, String secteur, double densite, double durete) {
        return new Echantillon(null, code, TypeEchantillon.ROCHE, Instant.parse("2026-12-01T08:00:00Z"),
                new Site(secteur, 12), List.of(new Mesure("densite", densite, "g/cm³"),
                new Mesure("durete", durete, "Mohs")));
    }

    private static String code(String prefixe) {
        return prefixe + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
