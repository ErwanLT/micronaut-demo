package fr.eletutour.station.sas.quarantaine;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Contrainte maison : la dernière désinfection du vaisseau doit être assez récente pour lever la quarantaine.
 * <p>
 * {@code validatedBy} reste vide : chez Micronaut, le validateur est un bean, trouvé par le conteneur.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Constraint(validatedBy = {})
public @interface DesinfectionRecente {

    String message() default "désinfection trop ancienne : quarantaine obligatoire";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
