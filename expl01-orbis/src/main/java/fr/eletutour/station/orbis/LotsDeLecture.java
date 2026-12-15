package fr.eletutour.station.orbis;

import io.micronaut.context.annotation.Factory;
import io.micronaut.runtime.http.scope.RequestScope;
import org.dataloader.DataLoaderFactory;
import org.dataloader.DataLoaderRegistry;
import org.dataloader.MappedBatchLoader;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import static java.util.stream.Collectors.groupingBy;

/**
 * Les lecteurs par lot, contre le N+1.
 * <p>
 * Un {@code DataLoader} ne charge rien tout de suite : il note les clés demandées par tous les champs d'un même
 * niveau de la requête, puis fait un seul appel pour le lot. Micronaut GraphQL lit ce registre à chaque requête
 * HTTP ; {@link RequestScope} en donne un neuf à chaque fois, pour que le cache d'un DataLoader ne survive pas à
 * la requête qui l'a rempli.
 */
@Factory
class LotsDeLecture {

    static final String CIVILISATIONS = "civilisations";
    static final String ARCHIVES_PAR_CIVILISATION = "archivesParCivilisation";

    @RequestScope
    DataLoaderRegistry registre(CivilisationRepository civilisations, ArchiveRepository archives,
                                Bibliothecaire bibliothecaire) {
        MappedBatchLoader<Long, Civilisation> parId = ids -> bibliothecaire.horsBoucle(() ->
                civilisations.findByIdIn(ids).stream()
                        .collect(Collectors.toMap(Civilisation::id, Function.identity())));
        MappedBatchLoader<Long, List<Archive>> parCivilisation = ids -> bibliothecaire.horsBoucle(() ->
                archives.findByCivilisationIdInOrderByTitre(ids).stream()
                        .collect(groupingBy(Archive::civilisationId)));

        DataLoaderRegistry registre = new DataLoaderRegistry();
        registre.register(CIVILISATIONS, DataLoaderFactory.newMappedDataLoader(parId));
        registre.register(ARCHIVES_PAR_CIVILISATION, DataLoaderFactory.newMappedDataLoader(parCivilisation));
        return registre;
    }
}
