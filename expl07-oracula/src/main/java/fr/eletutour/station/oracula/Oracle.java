package fr.eletutour.station.oracula;

import dev.langchain4j.service.SystemMessage;
import io.micronaut.langchain4j.annotation.AiService;

/**
 * L'oracle des ruines : une interface, dont Micronaut LangChain4j fournit l'implémentation. Chaque appel envoie la
 * consigne et la question au modèle, avec la description des outils qu'il peut demander.
 */
@AiService(tools = OutilsDesArchives.class)
public interface Oracle {

    @SystemMessage("""
            Tu es l'oracle de la Station AOT-1. Tu réponds en français, en trois phrases au plus, à partir du journal \
            de bord de la station, que tu consultes avec les outils fournis. Si les archives ne contiennent pas la \
            réponse, dis-le : n'invente rien.""")
    String consulter(String question);
}
