package fr.eletutour.station;

import io.micronaut.runtime.Micronaut;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;

/**
 * Point d'entrée de la Station AOT-1.
 * <p>
 * {@link OpenAPIDefinition} donne son titre et sa version au manuel de bord, écrit pendant la compilation.
 */
@OpenAPIDefinition(info = @Info(
        title = "Station AOT-1",
        version = "1.0",
        description = "Le sas d'amarrage de la Station AOT-1 : état de la station et quarantaine des vaisseaux."))
public class Application {

    public static void main(String[] args) {
        Micronaut.run(Application.class, args);
    }
}
