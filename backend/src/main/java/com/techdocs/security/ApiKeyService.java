package com.techdocs.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

import org.springframework.stereotype.Component;

import com.techdocs.config.AppProperties;

/**
 * Valida API keys. Solo guarda el hash SHA-256 de cada clave y las compara en tiempo constante,
 * para no filtrar información por diferencias de tiempo de respuesta.
 */
@Component
public class ApiKeyService {

    static final int MIN_KEY_LENGTH = 24;

    private final List<byte[]> keyDigests;

    public ApiKeyService(AppProperties properties) {
        List<String> keys = properties.security() == null || properties.security().apiKeys() == null
                ? List.of()
                : properties.security().apiKeys().stream().map(String::strip).filter(key -> !key.isEmpty()).toList();
        if (keys.isEmpty()) {
            throw new IllegalStateException(
                    "Defina la variable API_KEYS con al menos una clave (mínimo " + MIN_KEY_LENGTH + " caracteres)");
        }
        if (keys.stream().anyMatch(key -> key.length() < MIN_KEY_LENGTH)) {
            throw new IllegalStateException("Cada API key debe tener al menos " + MIN_KEY_LENGTH + " caracteres");
        }
        this.keyDigests = keys.stream().map(ApiKeyService::sha256).toList();
    }

    /**
     * Indica si la clave recibida es válida.
     *
     * @param candidate clave enviada por el cliente
     * @return true si coincide con alguna clave configurada
     */
    public boolean matches(String candidate) {
        if (candidate == null || candidate.isEmpty()) {
            return false;
        }
        byte[] digest = sha256(candidate);
        boolean found = false;
        for (byte[] known : keyDigests) {
            found |= MessageDigest.isEqual(known, digest);
        }
        return found;
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }
}
