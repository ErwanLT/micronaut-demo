package fr.eletutour.station.oracula;

import io.micronaut.http.annotation.Body;
import io.micronaut.http.client.exceptions.HttpClientException;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Post;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import jakarta.validation.Valid;

/**
 * Le guichet de l'oracle. L'appel au modèle bloque le temps de la génération, souvent plusieurs secondes : il ne
 * doit pas occuper la boucle d'événements de Netty.
 */
@Controller("/oracle")
@ExecuteOn(TaskExecutors.BLOCKING)
class OracleController {

    private final Oracle oracle;

    OracleController(Oracle oracle) {
        this.oracle = oracle;
    }

    @Post
    Reponse consulter(@Body @Valid Consultation consultation) {
        try {
            return new Reponse(oracle.consulter(consultation.question()));
        } catch (HttpClientException silence) {
            // Micronaut LangChain4j appelle Ollama avec le client HTTP de Micronaut : ses erreurs arrivent telles quelles.
            throw new OracleMuetException(silence);
        }
    }
}
