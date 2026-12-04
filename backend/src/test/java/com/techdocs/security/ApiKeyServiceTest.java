package com.techdocs.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.techdocs.TestData;
import com.techdocs.config.AppProperties;

class ApiKeyServiceTest {

    private static final String SECOND_KEY = "second-key-0123456789-abcdefgh";

    private AppProperties withKeys(List<String> keys) {
        AppProperties base = TestData.properties();
        return new AppProperties(base.cors(), base.upload(), base.search(), base.processing(), base.sse(),
                new AppProperties.Security(keys), base.rateLimit());
    }

    @Test
    @DisplayName("Acepta cualquiera de las claves configuradas")
    void matchesConfiguredKeys() {
        ApiKeyService service = new ApiKeyService(withKeys(List.of(TestData.API_KEY, SECOND_KEY)));

        assertThat(service.matches(TestData.API_KEY)).isTrue();
        assertThat(service.matches(SECOND_KEY)).isTrue();
    }

    @Test
    @DisplayName("Rechaza claves incorrectas, vacías o nulas")
    void rejectsInvalidCandidates() {
        ApiKeyService service = new ApiKeyService(withKeys(List.of(TestData.API_KEY)));

        assertThat(service.matches("otra-clave")).isFalse();
        assertThat(service.matches("")).isFalse();
        assertThat(service.matches(null)).isFalse();
    }

    @Test
    @DisplayName("No arranca sin claves configuradas")
    void failsWithoutKeys() {
        assertThatThrownBy(() -> new ApiKeyService(withKeys(List.of(" "))))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("API_KEYS");
        assertThatThrownBy(() -> new ApiKeyService(withKeys(null))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("No arranca con claves demasiado cortas")
    void failsWithShortKeys() {
        assertThatThrownBy(() -> new ApiKeyService(withKeys(List.of("corta"))))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("24");
    }
}
