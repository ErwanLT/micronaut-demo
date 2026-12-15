package fr.eletutour.station.telemetrie;

import io.micronaut.context.annotation.Factory;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SpanProcessor;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import jakarta.inject.Singleton;

/**
 * En test, les spans sont gardés en mémoire pour être inspectés. Micronaut Tracing branche tout bean
 * {@link SpanProcessor} sur le SDK OpenTelemetry qu'il construit.
 */
@Factory
class SpansEnMemoire {

    @Singleton
    InMemorySpanExporter exporteur() {
        return InMemorySpanExporter.create();
    }

    @Singleton
    SpanProcessor processeur(InMemorySpanExporter exporteur) {
        return SimpleSpanProcessor.create(exporteur);
    }
}
