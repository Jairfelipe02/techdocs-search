package com.techdocs.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FixedWindowRateLimiterTest {

    private final AtomicLong now = new AtomicLong(1_000);
    private final FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(now::get);

    @Test
    @DisplayName("Permite hasta el límite y bloquea la siguiente petición")
    void blocksAfterLimit() {
        assertThat(limiter.tryAcquire("ip", 2)).isTrue();
        assertThat(limiter.tryAcquire("ip", 2)).isTrue();
        assertThat(limiter.tryAcquire("ip", 2)).isFalse();
    }

    @Test
    @DisplayName("Cada clave tiene su propio contador")
    void keysAreIndependent() {
        limiter.tryAcquire("a", 1);

        assertThat(limiter.tryAcquire("a", 1)).isFalse();
        assertThat(limiter.tryAcquire("b", 1)).isTrue();
    }

    @Test
    @DisplayName("Reinicia el contador al terminar la ventana")
    void resetsAfterWindow() {
        limiter.tryAcquire("ip", 1);
        assertThat(limiter.tryAcquire("ip", 1)).isFalse();

        now.addAndGet(FixedWindowRateLimiter.WINDOW_MS);

        assertThat(limiter.tryAcquire("ip", 1)).isTrue();
    }

    @Test
    @DisplayName("Elimina las claves vencidas para no crecer sin límite")
    void purgesExpiredKeys() {
        limiter.tryAcquire("old", 5);
        now.addAndGet(FixedWindowRateLimiter.WINDOW_MS * 2);

        limiter.tryAcquire("new", 5);

        assertThat(limiter.trackedKeys()).isEqualTo(1);
    }
}
