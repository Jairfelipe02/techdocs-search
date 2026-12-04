package com.techdocs.security;

import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** Identidad que se asigna a un cliente que presentó una API key válida. */
public final class ApiKeyAuthentication {

    private static final String PRINCIPAL = "api-client";
    private static final String ROLE = "ROLE_API";

    private ApiKeyAuthentication() {
    }

    /** Crea una autenticación nueva para un cliente de API key. */
    public static Authentication create() {
        return UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL, null,
                List.of(new SimpleGrantedAuthority(ROLE)));
    }
}
