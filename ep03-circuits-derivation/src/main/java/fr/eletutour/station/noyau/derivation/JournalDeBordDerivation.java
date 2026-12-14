package fr.eletutour.station.noyau.derivation;

import io.micronaut.aop.InterceptorBean;
import io.micronaut.aop.MethodInterceptor;
import io.micronaut.aop.MethodInvocationContext;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Intercepteur de la dérivation : journalise chaque appel d'un circuit annoté {@link Derivation}.
 * <p>
 * Il tourne autour de la méthode réelle : on peut agir avant, après, sur le retour ou sur l'exception.
 * La classe générée à la compilation sous-classe la cible et appelle cet intercepteur.
 */
@Singleton
@InterceptorBean(Derivation.class)
public class JournalDeBordDerivation implements MethodInterceptor<Object, Object> {

    private static final Logger LOG = LoggerFactory.getLogger(JournalDeBordDerivation.class);

    private final List<String> journal = new CopyOnWriteArrayList<>();

    @Override
    public Object intercept(MethodInvocationContext<Object, Object> context) {
        String circuit = context.getDeclaringType().getSimpleName() + "." + context.getMethodName();
        // BEFORE
        journal.add("BEFORE " + circuit);
        LOG.info("Dérivation avant -> {}", circuit);
        try {
            Object resultat = context.proceed();
            // AFTER RETURNING : une méthode void n'a pas de valeur à afficher.
            String retour = context.getReturnType().isVoid() ? circuit : circuit + "=" + resultat;
            journal.add("AFTER_RETURNING " + retour);
            LOG.info("Dérivation retour <- {}", retour);
            return resultat;
        } catch (Throwable e) {
            // AFTER THROWING : Throwable, pour voir aussi les Error et les exceptions vérifiées que Micronaut
            // relance sans les déclarer. Le compilateur accepte le « throw e » : proceed() ne déclare rien de vérifié.
            String erreur = circuit + "!" + e.getClass().getSimpleName();
            journal.add("AFTER_THROWING " + erreur);
            LOG.info("Dérivation erreur <- {}", erreur);
            throw e;
        } finally {
            // AFTER (toujours exécuté)
            journal.add("AFTER " + circuit);
            LOG.info("Dérivation après -- {}", circuit);
        }
    }

    public List<String> journal() {
        return List.copyOf(journal);
    }

    public void effacer() {
        journal.clear();
    }
}
