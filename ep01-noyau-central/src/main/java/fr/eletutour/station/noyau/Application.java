package fr.eletutour.station.noyau;

import io.micronaut.context.ApplicationContext;
import io.micronaut.runtime.Micronaut;

/**
 * Point d'entrée de la Station AOT-1.
 * <p>
 * Aucun serveur HTTP ici : le contexte démarre, la séquence d'allumage s'exécute, puis le contexte est fermé.
 * La fermeture explicite déclenche les {@code @PreDestroy} (mise en veille du support de vie).
 */
public class Application {

    public static void main(String[] args) {
        try (ApplicationContext station = Micronaut.run(Application.class, args)) {
            // La séquence d'allumage s'est exécutée sur StartupEvent ; rien d'autre à faire.
        }
    }
}
