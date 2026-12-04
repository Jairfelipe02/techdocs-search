package com.techdocs.security;

import java.io.IOException;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Defensa CSRF para la sesión por cookie: las peticiones que modifican estado deben traer la
 * cabecera {@code X-Requested-With}. Un sitio externo no puede enviarla sin pasar por CORS
 * (que solo permite el origen configurado). Se suma a la cookie {@code SameSite=Strict}.
 * Los clientes con API key no usan cookies, así que quedan exentos.
 */
public class CsrfHeaderFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Requested-With";

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private final SecurityResponseWriter writer;

    public CsrfHeaderFilter(SecurityResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean unsafe = !SAFE_METHODS.contains(request.getMethod());
        boolean usesApiKey = request.getHeader(ApiKeyAuthenticationFilter.HEADER) != null;
        if (unsafe && !usesApiKey && request.getHeader(HEADER) == null) {
            writer.write(response, HttpStatus.FORBIDDEN, "Prohibido", "Acceso denegado");
            return;
        }
        chain.doFilter(request, response);
    }
}
