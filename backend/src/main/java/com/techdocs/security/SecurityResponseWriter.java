package com.techdocs.security;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Escribe respuestas de error de seguridad con el mismo formato RFC 7807 que el resto de la API. */
@Component
public class SecurityResponseWriter {

    private static final String UNAUTHORIZED_DETAIL = "Credenciales inválidas o ausentes";
    private static final String FORBIDDEN_DETAIL = "Acceso denegado";

    private final ObjectMapper mapper;

    public SecurityResponseWriter(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    /** Punto de entrada para peticiones sin autenticar (401). */
    public void unauthorized(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        write(response, HttpStatus.UNAUTHORIZED, "No autenticado", UNAUTHORIZED_DETAIL);
    }

    /** Manejador de acceso denegado (403). */
    public void forbidden(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        write(response, HttpStatus.FORBIDDEN, "Prohibido", FORBIDDEN_DETAIL);
    }

    /**
     * Escribe una respuesta de error JSON.
     *
     * @param response respuesta HTTP
     * @param status código HTTP
     * @param title título corto
     * @param detail detalle seguro para el cliente
     */
    public void write(HttpServletResponse response, HttpStatus status, String title, String detail)
            throws IOException {
        if (response.isCommitted()) {
            return;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("timestamp", Instant.now().toString());
        body.put("correlationId", MDC.get("correlationId"));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), body);
    }
}
