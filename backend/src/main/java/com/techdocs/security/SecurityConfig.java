package com.techdocs.security;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.techdocs.config.AppProperties;

/**
 * Seguridad HTTP: toda la API exige autenticación (API key por cabecera o sesión por cookie
 * HttpOnly tras el login). Solo son públicos el login y el health check.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String CSP_POLICY = "default-src 'none'; frame-ancestors 'none'";
    private static final long HSTS_SECONDS = 31_536_000;
    private static final long CORS_MAX_AGE_SECONDS = 3600;

    /**
     * Define la cadena de filtros. CSRF de Spring se deshabilita a propósito: la API no usa
     * formularios y la sesión se protege con {@code SameSite=Strict}, CORS restringido y el
     * filtro {@link CsrfHeaderFilter}.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ApiKeyService keys,
                                                   SecurityResponseWriter writer, AppProperties properties)
            throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CSP_POLICY))
                        .frameOptions(frame -> frame.deny())
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(HSTS_SECONDS))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .permissionsPolicyHeader(permissions -> permissions
                                .policy("geolocation=(), microphone=(), camera=()")))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(writer::unauthorized)
                        .accessDeniedHandler(writer::forbidden))
                .addFilterBefore(new RateLimitFilter(new FixedWindowRateLimiter(), properties.rateLimit(), writer),
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new CsrfHeaderFilter(writer), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new ApiKeyAuthenticationFilter(keys, writer),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** CORS: solo los orígenes configurados, con credenciales para la cookie de sesión. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(AppProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.cors().allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-API-Key", "X-Requested-With", "X-Correlation-Id"));
        config.setExposedHeaders(List.of("X-Correlation-Id", "Location", "Retry-After"));
        config.setAllowCredentials(true);
        config.setMaxAge(CORS_MAX_AGE_SECONDS);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
