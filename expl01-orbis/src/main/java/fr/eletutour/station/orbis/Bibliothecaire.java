package fr.eletutour.station.orbis;

import graphql.GraphqlErrorBuilder;
import graphql.execution.DataFetcherResult;
import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import io.micronaut.scheduling.TaskExecutors;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import org.dataloader.DataLoader;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

/**
 * Les résolveurs (« data fetchers ») : une méthode par champ du schéma qui ne se lit pas directement dans le
 * record. Les autres champs ({@code titre}, {@code nom}...) sont lus par graphql-java dans les accesseurs.
 * <p>
 * Micronaut GraphQL exécute la requête sur la boucle d'événements de Netty, et rien ne l'empêche d'y lancer du
 * JDBC. Chaque accès à la base part donc sur le pool {@code blocking}, comme un contrôleur qui le demande avec
 * {@code @ExecuteOn}.
 */
@Singleton
class Bibliothecaire {

    private final ArchiveRepository archives;
    private final CivilisationRepository civilisations;
    private final ExecutorService blocage;

    Bibliothecaire(ArchiveRepository archives, CivilisationRepository civilisations,
                   @Named(TaskExecutors.BLOCKING) ExecutorService blocage) {
        this.archives = archives;
        this.civilisations = civilisations;
        this.blocage = blocage;
    }

    /** Lance un accès à la base hors de la boucle d'événements. */
    <T> CompletableFuture<T> horsBoucle(Supplier<T> lecture) {
        return CompletableFuture.supplyAsync(lecture, blocage);
    }

    /** {@code Query.archives(ere)}. */
    DataFetcher<CompletableFuture<List<Archive>>> archives() {
        return env -> {
            Integer ere = env.getArgument("ere");
            return horsBoucle(() -> ere == null ? archives.findAllOrderByTitre() : archives.findByEreOrderByTitre(ere));
        };
    }

    /** {@code Query.civilisations}. */
    DataFetcher<CompletableFuture<List<Civilisation>>> civilisations() {
        return env -> horsBoucle(civilisations::findAllOrderByNom);
    }

    /** {@code Archive.civilisation} : demandé au DataLoader, pas à la base. */
    DataFetcher<CompletableFuture<Civilisation>> civilisationDeLArchive() {
        return env -> {
            Archive archive = env.getSource();
            DataLoader<Long, Civilisation> lot = env.getDataLoader(LotsDeLecture.CIVILISATIONS);
            return lot.load(archive.civilisationId());
        };
    }

    /** {@code Civilisation.archives} : idem, par lot. */
    DataFetcher<CompletableFuture<List<Archive>>> archivesDeLaCivilisation() {
        return env -> {
            Civilisation civilisation = env.getSource();
            DataLoader<Long, List<Archive>> lot = env.getDataLoader(LotsDeLecture.ARCHIVES_PAR_CIVILISATION);
            return lot.load(civilisation.id()).thenApply(liste -> liste == null ? List.of() : liste);
        };
    }

    /** {@code Mutation.deposerArchive} : refuse avec une erreur typée plutôt qu'une exception. */
    DataFetcher<CompletableFuture<DataFetcherResult<Archive>>> deposerArchive() {
        return env -> horsBoucle(() -> deposer(env));
    }

    private DataFetcherResult<Archive> deposer(DataFetchingEnvironment env) {
        String titre = env.getArgument("titre");
        int ere = env.getArgument("ere");
        String civilisation = env.getArgument("civilisationId");
        if (titre.isBlank()) {
            return refus(env, ErreurOrbis.TITRE_VIDE, "le titre d'une archive ne peut pas être vide");
        }
        Long civilisationId = identifiant(civilisation);
        if (civilisationId == null || !civilisations.existsById(civilisationId)) {
            return refus(env, ErreurOrbis.CIVILISATION_INCONNUE,
                    "aucune civilisation " + civilisation + " dans les archives d'Orbis");
        }
        Archive deposee = archives.save(new Archive(null, titre.strip(), ere, civilisationId));
        return DataFetcherResult.<Archive>newResult().data(deposee).build();
    }

    /** Un {@code ID} GraphQL est une chaîne : celles qui ne sont pas des nombres ne désignent aucune civilisation. */
    private static Long identifiant(String id) {
        try {
            return Long.valueOf(id);
        } catch (NumberFormatException illisible) {
            return null;
        }
    }

    private static DataFetcherResult<Archive> refus(DataFetchingEnvironment env, ErreurOrbis code, String message) {
        return DataFetcherResult.<Archive>newResult()
                .error(GraphqlErrorBuilder.newError(env).errorType(code).message(message).build())
                .build();
    }
}
