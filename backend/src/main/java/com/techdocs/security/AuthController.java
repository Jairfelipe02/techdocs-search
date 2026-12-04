package com.techdocs.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.techdocs.shared.error.InvalidCredentialsException;

/** Inicio y cierre de sesión con API key. La sesión viaja en una cookie HttpOnly. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final ApiKeyService keys;
    private final SecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();

    public AuthController(ApiKeyService keys) {
        this.keys = keys;
    }

    /**
     * Valida la API key y abre una sesión. Rota el identificador de sesión para evitar fijación.
     * Responde 204 sin cuerpo; el navegador guarda la cookie y la clave no se almacena en el cliente.
     */
    @PostMapping("/login")
    public ResponseEntity<Void> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
                                      HttpServletResponse response) {
        if (!keys.matches(body.apiKey())) {
            log.warn("Intento de inicio de sesión fallido desde {}", request.getRemoteAddr());
            throw new InvalidCredentialsException();
        }
        if (request.getSession(false) != null) {
            request.changeSessionId();
        } else {
            request.getSession(true);
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(ApiKeyAuthentication.create());
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
        return ResponseEntity.noContent().build();
    }

    /** Confirma que la sesión actual es válida (la cadena de seguridad ya exige autenticación). */
    @GetMapping("/me")
    public ResponseEntity<Void> me() {
        return ResponseEntity.noContent().build();
    }

    /** Cierra la sesión e invalida la cookie. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }
}
