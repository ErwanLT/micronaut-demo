package fr.eletutour.station.tempestas;

import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.micronaut.websocket.WebSocketClient;
import io.micronaut.websocket.WebSocketSession;
import io.micronaut.websocket.annotation.ClientWebSocket;
import io.micronaut.websocket.annotation.OnMessage;
import io.micronaut.websocket.annotation.OnOpen;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La radio des pilotes en WebSocket : un canal par fréquence, et personne n'entend les autres canaux. */
@MicronautTest
class RadioDesPilotesTest {

    @Inject
    @Client("/")
    WebSocketClient radio;

    @Test
    void unMessageArriveAuxAutresPilotesDuCanal() throws Exception {
        try (Poste vega = connecter("canal-7", "VEGA"); Poste lyra = connecter("canal-7", "LYRA")) {
            attendre(vega, "LYRA a rejoint canal-7");

            lyra.send("Grêle au cap 270, je descends");

            MessageRadio recu = attendre(vega, "Grêle au cap 270, je descends");
            assertEquals("LYRA", recu.de());
            assertEquals("message", recu.type());
        }
    }

    @Test
    void unAutreCanalNEntendRien() throws Exception {
        try (Poste vega = connecter("canal-1", "VEGA"); Poste orion = connecter("canal-2", "ORION")) {
            vega.send("Ici VEGA, canal 1");
            attendre(vega, "Ici VEGA, canal 1");

            // ORION entend sa propre arrivée sur canal-2, et rien de VEGA.
            Thread.sleep(500);
            assertTrue(orion.recus.stream().noneMatch(m -> m.de().equals("VEGA")), orion.recus.toString());
        }
    }

    @Test
    void unDepartEstAnnonce() throws Exception {
        try (Poste vega = connecter("canal-9", "VEGA")) {
            Poste lyra = connecter("canal-9", "LYRA");
            attendre(vega, "LYRA a rejoint canal-9");

            lyra.close();

            assertEquals("depart", attendre(vega, "LYRA a quitté canal-9").type());
        }
    }

    private Poste connecter(String canal, String indicatif) {
        return Mono.from(radio.connect(Poste.class, "/radio/" + canal + "/" + indicatif))
                .block(Duration.ofSeconds(5));
    }

    private static MessageRadio attendre(Poste poste, String texte) throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < limite) {
            MessageRadio recu = poste.recus.poll(100, TimeUnit.MILLISECONDS);
            if (recu != null && recu.texte().equals(texte)) {
                return recu;
            }
        }
        throw new AssertionError("jamais reçu : " + texte);
    }

    /** Un poste radio de test : il garde tout ce qu'il reçoit. */
    @ClientWebSocket
    abstract static class Poste implements AutoCloseable {

        final BlockingQueue<MessageRadio> recus = new LinkedBlockingQueue<>();

        private WebSocketSession session;

        @OnOpen
        void ouvrir(WebSocketSession session) {
            this.session = session;
        }

        abstract void send(String texte);

        @OnMessage
        void recevoir(MessageRadio message) {
            recus.add(message);
        }

        @Override
        public void close() {
            session.close();
        }
    }
}
