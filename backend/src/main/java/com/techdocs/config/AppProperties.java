package com.techdocs.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades tipadas del prefijo {@code app}.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Cors cors, Upload upload, Search search, Processing processing, Sse sse,
                            Security security, RateLimit rateLimit) {

    /** Configuración CORS. */
    public record Cors(List<String> allowedOrigins) { }

    /** Límites y formatos permitidos para la carga. */
    public record Upload(long maxSizeBytes, List<String> allowedExtensions, int maxPdfPages, int maxTextChars) { }

    /** Parámetros del motor de búsqueda. */
    public record Search(int maxPageSize, int snippetLength, int maxSnippets) { }

    /** Pool de procesamiento en segundo plano. */
    public record Processing(int corePoolSize, int maxPoolSize, int queueCapacity) { }

    /** Parámetros de Server-Sent Events. */
    public record Sse(long timeoutMs, long heartbeatMs, int maxConnections) { }

    /** Credenciales de acceso: lista de API keys válidas (se comparan por hash). */
    public record Security(List<String> apiKeys) { }

    /** Peticiones permitidas por minuto y por IP de origen. */
    public record RateLimit(int requestsPerMinute, int uploadsPerMinute, int loginPerMinute) { }
}
