package com.techdocs.realtime;

import com.techdocs.document.domain.DocumentStatus;

/** Evento emitido cuando cambia el estado de un documento. */
public record DocumentStatusEvent(String documentId, DocumentStatus status, String errorMessage) {
}
