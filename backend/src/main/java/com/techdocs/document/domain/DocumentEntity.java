package com.techdocs.document.domain;

import java.time.Instant;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Documento técnico persistido. El índice de texto de MongoDB (con pesos) cubre
 * título, etiquetas, autor, categoría y contenido. El idioma "none" evita el
 * stemming y mantiene las búsquedas de frases exactas.
 */
@Document(collection = "documents", language = "none")
public record DocumentEntity(
        @Id String id,
        @TextIndexed(weight = 10) String title,
        @TextIndexed(weight = 3) String author,
        @TextIndexed(weight = 3) String category,
        @TextIndexed(weight = 5) List<String> tags,
        String version,
        String fileName,
        FileType fileType,
        long sizeBytes,
        DocumentStatus status,
        String errorMessage,
        @TextIndexed(weight = 1) String content,
        Instant createdAt,
        Instant indexedAt) {

    /** Documento recién recibido, a la espera de procesamiento. */
    public static DocumentEntity processing(DocumentMetadata metadata, String fileName, FileType fileType,
                                            long sizeBytes) {
        return new DocumentEntity(null, metadata.title(), metadata.author(), metadata.category(),
                List.copyOf(metadata.tags()), metadata.version(), fileName, fileType, sizeBytes,
                DocumentStatus.PROCESANDO, null, null, Instant.now(), null);
    }

    /** Copia marcada como indexada con el texto extraído. */
    public DocumentEntity indexed(String extractedText) {
        return new DocumentEntity(id, title, author, category, tags, version, fileName, fileType, sizeBytes,
                DocumentStatus.INDEXADO, null, extractedText, createdAt, Instant.now());
    }

    /** Copia marcada con error de procesamiento. */
    public DocumentEntity failed(String reason) {
        return new DocumentEntity(id, title, author, category, tags, version, fileName, fileType, sizeBytes,
                DocumentStatus.ERROR, reason, null, createdAt, null);
    }
}
