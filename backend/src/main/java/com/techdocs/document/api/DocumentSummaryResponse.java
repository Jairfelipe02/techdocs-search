package com.techdocs.document.api;

import java.time.Instant;
import java.util.List;

import com.techdocs.document.domain.DocumentEntity;
import com.techdocs.document.domain.DocumentStatus;

/** Vista resumida de un documento para listados. */
public record DocumentSummaryResponse(
        String id,
        String title,
        String author,
        String category,
        List<String> tags,
        String version,
        String fileName,
        DocumentStatus status,
        String errorMessage,
        Instant createdAt) {

    /** Construye el resumen a partir de la entidad. */
    public static DocumentSummaryResponse from(DocumentEntity doc) {
        return new DocumentSummaryResponse(doc.id(), doc.title(), doc.author(), doc.category(), doc.tags(),
                doc.version(), doc.fileName(), doc.status(), doc.errorMessage(), doc.createdAt());
    }
}
