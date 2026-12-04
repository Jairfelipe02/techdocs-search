package com.techdocs.shared.error;

/** Credenciales de acceso inválidas (HTTP 401). El mensaje es deliberadamente genérico. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Credenciales inválidas");
    }
}
