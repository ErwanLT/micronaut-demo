package fr.eletutour.station.sas.quarantaine;

import io.micronaut.context.annotation.Property;
import io.micronaut.core.annotation.AnnotationValue;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.validation.validator.constraints.ConstraintValidator;
import io.micronaut.validation.validator.constraints.ConstraintValidatorContext;
import jakarta.inject.Singleton;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Le validateur de {@link DesinfectionRecente} est un bean : il reçoit l'horloge de bord (ép. 1) et la durée
 * de validité configurée (ép. 2), comme n'importe quel composant de la station.
 */
@Singleton
public class DesinfectionRecenteValidator implements ConstraintValidator<DesinfectionRecente, LocalDate> {

    private final Clock horloge;
    private final int validiteJours;

    public DesinfectionRecenteValidator(Clock horloge,
                                        @Property(name = "station.quarantaine.validite-jours") int validiteJours) {
        this.horloge = horloge;
        this.validiteJours = validiteJours;
    }

    @Override
    public boolean isValid(@Nullable LocalDate derniereDesinfection,
                           AnnotationValue<DesinfectionRecente> annotation,
                           ConstraintValidatorContext context) {
        if (derniereDesinfection == null) {
            return true; // @NotNull s'en charge
        }
        context.messageTemplate("désinfection de plus de " + validiteJours + " jours : quarantaine obligatoire");
        return !derniereDesinfection.isBefore(LocalDate.now(horloge).minusDays(validiteJours));
    }
}
