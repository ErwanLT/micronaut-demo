package fr.eletutour.station.oracula;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.ollama.OllamaChatModel;
import io.micronaut.context.annotation.Replaces;
import io.micronaut.context.annotation.Requires;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Un modèle de langage scripté, à la place d'Ollama : il demande l'outil qu'on lui a dit de demander, puis répond
 * en recopiant ce que l'outil a rendu. Le reste de la chaîne est réel : le service IA, l'appel de l'outil par
 * LangChain4j, la requête SQL sur PostgreSQL.
 */
@Singleton
@Replaces(OllamaChatModel.class)
@Requires(property = "oracula.test.oracle-scripte", value = "true")
class OracleScripte implements ChatModel {

    private volatile String outil;
    private volatile String arguments;
    private final List<ChatRequest> requetes = new CopyOnWriteArrayList<>();

    /** Le prochain appel d'outil que le modèle demandera. */
    void demanderraOutil(String outil, String arguments) {
        this.outil = outil;
        this.arguments = arguments;
        requetes.clear();
    }

    List<ChatRequest> requetes() {
        return List.copyOf(requetes);
    }

    @Override
    public ChatResponse doChat(ChatRequest requete) {
        requetes.add(requete);
        ChatMessage dernier = requete.messages().getLast();
        if (dernier instanceof ToolExecutionResultMessage resultat) {
            return ChatResponse.builder().aiMessage(AiMessage.from("Les ruines répondent : " + resultat.text())).build();
        }
        ToolExecutionRequest appel = ToolExecutionRequest.builder().id("appel-1").name(outil).arguments(arguments).build();
        return ChatResponse.builder().aiMessage(AiMessage.from(appel)).build();
    }
}
