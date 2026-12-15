package fr.eletutour.station.tempestas;

import io.micronaut.http.MediaType;
import io.micronaut.websocket.WebSocketBroadcaster;
import io.micronaut.websocket.WebSocketSession;
import io.micronaut.websocket.annotation.OnClose;
import io.micronaut.websocket.annotation.OnMessage;
import io.micronaut.websocket.annotation.OnOpen;
import io.micronaut.websocket.annotation.ServerWebSocket;
import org.reactivestreams.Publisher;

import java.util.function.Predicate;

/**
 * La radio des pilotes : une connexion WebSocket par pilote, dans les deux sens. Chaque canal est une fréquence ;
 * un message n'est diffusé qu'aux sessions ouvertes sur la même fréquence.
 * <p>
 * Les méthodes tournent sur la boucle d'événements de Netty : elles ne font que diffuser, sans rien bloquer.
 */
@ServerWebSocket("/radio/{canal}/{indicatif}")
class RadioDesPilotes {

    private final WebSocketBroadcaster diffuseur;

    RadioDesPilotes(WebSocketBroadcaster diffuseur) {
        this.diffuseur = diffuseur;
    }

    @OnOpen
    Publisher<MessageRadio> rejoindre(String canal, String indicatif, WebSocketSession session) {
        return diffuser(canal, new MessageRadio(indicatif, indicatif + " a rejoint " + canal, "arrivee"));
    }

    @OnMessage
    Publisher<MessageRadio> parler(String canal, String indicatif, String texte, WebSocketSession session) {
        return diffuser(canal, new MessageRadio(indicatif, texte, "message"));
    }

    @OnClose
    Publisher<MessageRadio> quitter(String canal, String indicatif, WebSocketSession session) {
        return diffuser(canal, new MessageRadio(indicatif, indicatif + " a quitté " + canal, "depart"));
    }

    private Publisher<MessageRadio> diffuser(String canal, MessageRadio message) {
        return diffuseur.broadcast(message, MediaType.APPLICATION_JSON_TYPE, memeCanal(canal));
    }

    private static Predicate<WebSocketSession> memeCanal(String canal) {
        return session -> session.isOpen() && canal.equals(session.getUriVariables().get("canal", String.class, null));
    }
}
