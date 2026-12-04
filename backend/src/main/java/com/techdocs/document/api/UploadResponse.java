package com.techdocs.document.api;

import com.techdocs.document.domain.DocumentStatus;

/** Respuesta inmediata de la carga: ID de seguimiento y estado inicial. */
public record UploadResponse(String id, DocumentStatus status) {
}
