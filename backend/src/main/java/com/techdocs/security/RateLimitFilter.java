package com.techdocs.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import com.techdocs.config.AppProperties;

/**
 * Limita las peticiones por IP de origen, con topes distintos para inicio de sesión (fuerza bruta),
 * carga de documentos y el resto de la API. Detrás de un proxy, configure
 * {@code server.forward-headers-strategy} para que la IP sea la del cliente real.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String DOCUMENTS_PATH = "/api/v1/documents";
    private static final String POST = "POST";
    private static final String RETRY_AFTER_SECONDS = "60";

    private enum Bucket { LOGIN, UPLOAD, API }

    private final FixedWindowRateLimiter limiter;
    private final AppProperties.RateLimit limits;
    private final SecurityResponseWriter writer;

    public RateLimitFilter(FixedWindowRateLimiter limiter, AppProperties.RateLimit limits,
                           SecurityResponseWriter writer) {
        this.limiter = limiter;
        this.limits = limits;
        this.writer = writer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Bucket bucket = bucketFor(request);
        if (!limiter.tryAcquire(bucket + ":" + request.getRemoteAddr(), limitFor(bucket))) {
            response.setHeader("Retry-After", RETRY_AFTER_SECONDS);
            writer.write(response, HttpStatus.TOO_MANY_REQUESTS, "Demasiadas peticiones",
                    "Se superó el límite de peticiones, intente nuevamente en un minuto");
            return;
        }
        chain.doFilter(request, response);
    }

    private Bucket bucketFor(HttpServletRequest request) {
        boolean post = POST.equals(request.getMethod());
        String path = request.getRequestURI();
        if (post && LOGIN_PATH.equals(path)) {
            return Bucket.LOGIN;
        }
        return post && DOCUMENTS_PATH.equals(path) ? Bucket.UPLOAD : Bucket.API;
    }

    private int limitFor(Bucket bucket) {
        return switch (bucket) {
            case LOGIN -> limits.loginPerMinute();
            case UPLOAD -> limits.uploadsPerMinute();
            case API -> limits.requestsPerMinute();
        };
    }
}
