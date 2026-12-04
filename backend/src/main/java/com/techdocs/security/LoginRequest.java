package com.techdocs.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Credencial enviada en el inicio de sesión. */
public record LoginRequest(@NotBlank @Size(max = 256) String apiKey) {

    /** Evita que la clave aparezca en logs o trazas si el objeto se imprime. */
    @Override
    public String toString() {
        return "LoginRequest[apiKey=***]";
    }
}
