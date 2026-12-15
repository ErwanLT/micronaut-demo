package fr.eletutour.station.orbis;

import graphql.GraphQL;
import graphql.schema.GraphQLSchema;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.SchemaGenerator;
import graphql.schema.idl.SchemaParser;
import graphql.schema.idl.TypeDefinitionRegistry;
import io.micronaut.context.annotation.Factory;
import io.micronaut.core.io.ResourceResolver;
import jakarta.inject.Singleton;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Le bean {@link GraphQL} que Micronaut GraphQL sert sur {@code /graphql} : le schéma lu dans
 * {@code schema.graphqls}, relié aux résolveurs du bibliothécaire.
 */
@Factory
class CatalogueGraphQL {

    @Singleton
    GraphQL graphQL(ResourceResolver ressources, Bibliothecaire bibliothecaire) {
        TypeDefinitionRegistry types = new SchemaParser().parse(lire(ressources, "classpath:schema.graphqls"));
        RuntimeWiring cablage = RuntimeWiring.newRuntimeWiring()
                .type("Query", t -> t
                        .dataFetcher("archives", bibliothecaire.archives())
                        .dataFetcher("civilisations", bibliothecaire.civilisations()))
                .type("Mutation", t -> t
                        .dataFetcher("deposerArchive", bibliothecaire.deposerArchive()))
                .type("Archive", t -> t
                        .dataFetcher("civilisation", bibliothecaire.civilisationDeLArchive()))
                .type("Civilisation", t -> t
                        .dataFetcher("archives", bibliothecaire.archivesDeLaCivilisation()))
                .build();
        GraphQLSchema schema = new SchemaGenerator().makeExecutableSchema(types, cablage);
        return GraphQL.newGraphQL(schema).build();
    }

    private static String lire(ResourceResolver ressources, String chemin) {
        try (InputStream flux = ressources.getResourceAsStream(chemin)
                .orElseThrow(() -> new IllegalStateException(chemin + " introuvable"))) {
            return new String(flux.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
