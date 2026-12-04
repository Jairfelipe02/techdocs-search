package com.techdocs.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentica peticiones que traen la cabecera {@code X-API-Key} (clientes programáticos).
 * No crea sesión: la clave debe enviarse en cada petición. Una clave incorrecta responde 401.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-Key";

    private final ApiKeyService keys;
    private final SecurityResponseWriter writer;

    public ApiKeyAuthenticationFilter(ApiKeyService keys, SecurityResponseWriter writer) {
        this.keys = keys;
        this.writer = writer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String candidate = request.getHeader(HEADER);
        if (candidate == null) {
            chain.doFilter(request, response);
            return;
        }
        if (!keys.matches(candidate)) {
            writer.write(response, HttpStatus.UNAUTHORIZED, "No autenticado", "Credenciales inválidas o ausentes");
            return;
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(ApiKeyAuthentication.create());
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }

    /** Las respuestas SSE vuelven a pasar por los filtros en el despacho asíncrono. */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }
}
