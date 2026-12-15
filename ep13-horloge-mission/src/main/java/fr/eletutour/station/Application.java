package fr.eletutour.station;

import io.micronaut.runtime.Micronaut;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

/**
 * Point d'entrée de la Station AOT-1.
 * <p>
 * {@link OpenAPIDefinition} donne son titre et sa version au manuel de bord, écrit pendant la compilation.
 */
@SecurityScheme(name = "badge", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "Jeton d'accès obtenu sur /login avec son badge d'équipage.")
@OpenAPIDefinition(info = @Info(
        title = "Station AOT-1",
        version = "1.0",
        description = "Le sas d'amarrage de la Station AOT-1 : état de la station et quarantaine des vaisseaux."))
public class Application {

    public static void main(String[] args) {
        Micronaut.run(Application.class, args);
    }
}
