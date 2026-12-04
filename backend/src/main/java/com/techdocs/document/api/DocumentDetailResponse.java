package com.techdocs.document.api;

import java.time.Instant;
import java.util.List;

import com.techdocs.document.domain.DocumentEntity;
import com.techdocs.document.domain.DocumentStatus;

/** Detalle completo de un documento: metadatos y cuerpo. */
public record DocumentDetailResponse(
        String id,
        String title,
        String author,
        String category,
        List<String> tags,
        String version,
        String fileName,
        String fileType,
        long sizeBytes,
        DocumentStatus status,
        String errorMessage,
        String content,
        Instant createdAt,
        Instant indexedAt) {

    /** Construye el detalle a partir de la entidad. */
    public static DocumentDetailResponse from(DocumentEntity doc) {
        return new DocumentDetailResponse(doc.id(), doc.title(), doc.author(), doc.category(), doc.tags(),
                doc.version(), doc.fileName(), doc.fileType().name(), doc.sizeBytes(), doc.status(),
                doc.errorMessage(), doc.content(), doc.createdAt(), doc.indexedAt());
    }
}
