package com.techdocs.shared.error;

/** El documento solicitado no existe (HTTP 404). */
public class DocumentNotFoundException extends RuntimeException {

    public DocumentNotFoundException(String id) {
        super("Documento no encontrado: " + id);
    }
}
