package fr.eletutour.station.acces;

import fr.eletutour.station.badge.Badges;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.json.JsonMapper;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static fr.eletutour.station.badge.Badges.LYRA;
import static fr.eletutour.station.badge.Badges.LYRA_MOT_DE_PASSE;
import static fr.eletutour.station.badge.Badges.VEGA;
import static fr.eletutour.station.badge.Badges.VEGA_MOT_DE_PASSE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest(transactional = false)
class ControleAccesTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    JsonMapper json;

    @Inject
    RegistreJetons registre;

    @Inject
    ArchivisteDesJetons archiviste;

    private HttpStatus statut(HttpRequest<?> requete) {
        try {
            return client.toBlocking().exchange(requete).getStatus();
        } catch (HttpClientResponseException e) {
            return e.getStatus();
        }
    }

    private Map<String, Object> charge(String jeton) throws IOException {
        byte[] octets = Base64.getUrlDecoder().decode(jeton.split("\\.")[1]);
        return json.readValue(octets, Argument.mapOf(String.class, Object.class));
    }

    private Map<String, Object> rafraichir(String jetonDeRafraichissement) {
        return client.toBlocking().retrieve(HttpRequest.POST("/oauth/access_token",
                        Map.of("grant_type", "refresh_token", "refresh_token", jetonDeRafraichissement)),
                Argument.mapOf(String.class, Object.class));
    }

    @Test
    void leBadgeSEchangeContreDesJetons() {
        Map<String, Object> reponse = Badges.connexion(client, VEGA, VEGA_MOT_DE_PASSE);

        assertEquals("Bearer", reponse.get("token_type"));
        assertEquals(900, reponse.get("expires_in"));
        assertEquals(VEGA, reponse.get("username"));
        assertTrue(reponse.containsKey("access_token"));
        assertTrue(reponse.containsKey("refresh_token"));
    }

    @Test
    void unMauvaisMotDePasseNObtientRien() {
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class,
                () -> Badges.connexion(client, VEGA, "pas-le-bon"));

        assertEquals(HttpStatus.UNAUTHORIZED, e.getStatus());
    }

    @Test
    void leJetonPorteLIdentiteEtLesRoles() throws IOException {
        Map<String, Object> charge = charge((String) Badges.connexion(client, VEGA, VEGA_MOT_DE_PASSE).get("access_token"));

        assertEquals(VEGA, charge.get("sub"));
        assertEquals(List.of("EQUIPAGE", "OFFICIER_DE_QUAI"), charge.get("roles"));
        assertEquals(900, ((Number) charge.get("exp")).intValue() - ((Number) charge.get("iat")).intValue());
    }

    @Test
    void leJetonOuvreLesPortes() {
        assertEquals(HttpStatus.OK, statut(HttpRequest.GET("/sas/amarrages")
                .bearerAuth(Badges.jeton(client, LYRA, LYRA_MOT_DE_PASSE))));
    }

    @Test
    void leMotDePasseNOuvrePlusRienDirectement() {
        assertEquals(HttpStatus.UNAUTHORIZED,
                statut(HttpRequest.GET("/sas/amarrages").basicAuth(VEGA, VEGA_MOT_DE_PASSE)));
    }

    @Test
    void unJetonFalsifieEstRefuse() {
        // Lyra se donne le rôle d'officière de quai en réécrivant la charge du jeton, sans pouvoir le re-signer.
        String[] parties = Badges.jeton(client, LYRA, LYRA_MOT_DE_PASSE).split("\\.");
        String fausseCharge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"lyra\",\"roles\":[\"EQUIPAGE\",\"OFFICIER_DE_QUAI\"],\"exp\":4102444800}").getBytes());
        String falsifie = parties[0] + "." + fausseCharge + "." + parties[2];

        assertEquals(HttpStatus.UNAUTHORIZED, statut(HttpRequest.GET("/sas/amarrages").bearerAuth(falsifie)));
    }

    @Test
    void leJetonDeRafraichissementDonneUnNouveauJeton() {
        Map<String, Object> connexion = Badges.connexion(client, LYRA, LYRA_MOT_DE_PASSE);

        String nouveau = (String) rafraichir((String) connexion.get("refresh_token")).get("access_token");

        assertEquals(HttpStatus.OK, statut(HttpRequest.GET("/equipage/badge").bearerAuth(nouveau)));
    }

    @Test
    void rendreSonBadgeRevoqueLesJetonsDeRafraichissement() {
        Map<String, Object> connexion = Badges.connexion(client, LYRA, LYRA_MOT_DE_PASSE);
        String acces = (String) connexion.get("access_token");

        assertEquals(HttpStatus.NO_CONTENT, statut(HttpRequest.POST("/equipage/deconnexion", "").bearerAuth(acces)));

        HttpClientResponseException e = assertThrows(HttpClientResponseException.class,
                () -> rafraichir((String) connexion.get("refresh_token")));
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertEquals("invalid_grant", e.getResponse().getBody(Map.class).orElseThrow().get("error"));
        // Limite assumée : le jeton d'accès, lui, reste valide jusqu'à son expiration.
        assertEquals(HttpStatus.OK, statut(HttpRequest.GET("/equipage/badge").bearerAuth(acces)));
    }

    @Test
    void lesJetonsDeRafraichissementNeSontPasStockesEnClair() {
        String jeton = (String) Badges.connexion(client, VEGA, VEGA_MOT_DE_PASSE).get("refresh_token");
        // Le jeton remis au client est signé (JWS) ; sa charge est la clé que la persistance reçoit.
        String cle = new String(Base64.getUrlDecoder().decode(jeton.split("\\.")[1]));

        assertTrue(registre.findById(RegistreJetons.empreinte(cle)).isPresent());
        assertFalse(registre.findAll().stream()
                .anyMatch(j -> j.empreinte().equals(cle) || j.empreinte().equals(jeton)));
    }

    @Test
    void unJetonDeRafraichissementTropAncienEstRefuse() {
        String cle = "ancien-" + java.util.UUID.randomUUID();
        registre.save(new JetonRafraichissement(RegistreJetons.empreinte(cle), VEGA, false,
                java.time.Instant.now().minus(java.time.Duration.ofDays(31))));

        io.micronaut.security.errors.OauthErrorResponseException e = assertThrows(
                io.micronaut.security.errors.OauthErrorResponseException.class,
                () -> reactor.core.publisher.Mono.from(archiviste.getAuthentication(cle)).block());
        assertEquals("jeton de rafraîchissement expiré", e.getErrorDescription());
    }
}
