package fr.eletutour.station.noyau.derivation;

import io.micronaut.aop.Around;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marque un circuit à dériver : chaque appel est intercepté et journalisé.
 * <p>
 * L'intercepteur est généré à la compilation (pas de proxy dynamique au runtime).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
@Around
public @interface Derivation {
}
