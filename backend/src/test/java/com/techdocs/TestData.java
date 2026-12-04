package com.techdocs;

import java.util.List;

import com.techdocs.config.AppProperties;
import com.techdocs.document.domain.DocumentMetadata;

/** Datos y utilidades compartidas por las pruebas. */
public final class TestData {

    /** API key de pruebas (24+ caracteres, solo válida en el entorno de test). */
    public static final String API_KEY = "test-api-key-0123456789-abcdef";

    private TestData() {
    }

    public static AppProperties properties() {
        return new AppProperties(
                new AppProperties.Cors(List.of("http://localhost:4200")),
                new AppProperties.Upload(1024 * 1024, List.of("txt", "md", "pdf"), 5, 1000),
                new AppProperties.Search(50, 120, 3),
                new AppProperties.Processing(1, 1, 1),
                new AppProperties.Sse(60_000, 25_000, 2),
                new AppProperties.Security(List.of(API_KEY)),
                new AppProperties.RateLimit(100, 100, 3));
    }

    public static DocumentMetadata metadata(String title) {
        return new DocumentMetadata(title, "Ana Pérez", "Arquitectura", List.of("api", "guia"), "1.0.0");
    }
}
