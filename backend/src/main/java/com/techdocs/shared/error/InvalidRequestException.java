package com.techdocs.shared.error;

/** Solicitud inválida detectada por reglas de negocio (HTTP 400). */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
