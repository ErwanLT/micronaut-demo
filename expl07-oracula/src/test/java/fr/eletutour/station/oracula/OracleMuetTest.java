package fr.eletutour.station.oracula;

import io.micronaut.context.annotation.Property;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Le vrai modèle Ollama, pointé vers un port où rien n'écoute. */
@MicronautTest(transactional = false)
@Property(name = "langchain4j.ollama.base-url", value = "http://localhost:1")
@Property(name = "langchain4j.ollama.chat-model.max-retries", value = "0")
class OracleMuetTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Test
    void unOracleInjoignableDonneUn503() {
        HttpClientResponseException refus = assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().retrieve(HttpRequest.POST("/oracle", Map.of("question", "Es-tu là ?"))));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, refus.getStatus());
        assertEquals(MediaType.APPLICATION_JSON_PROBLEM_TYPE, refus.getResponse().getContentType().orElseThrow());
        String corps = refus.getResponse().getBody(String.class).orElseThrow();
        assertTrue(corps.contains("l'oracle ne répond pas"), corps);
    }
}
