package com.techdocs.security;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/** Limitador de peticiones por clave con ventana fija de un minuto, en memoria. */
public class FixedWindowRateLimiter {

    static final long WINDOW_MS = 60_000;

    private record Window(long startedAt, int count) { }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong lastPurge = new AtomicLong();
    private final LongSupplier clock;

    public FixedWindowRateLimiter() {
        this(System::currentTimeMillis);
    }

    FixedWindowRateLimiter(LongSupplier clock) {
        this.clock = clock;
        this.lastPurge.set(clock.getAsLong());
    }

    /**
     * Registra una petición y indica si está dentro del límite.
     *
     * @param key identificador del cliente y del tipo de operación
     * @param limit máximo de peticiones por ventana
     * @return true si la petición se permite
     */
    public boolean tryAcquire(String key, int limit) {
        long now = clock.getAsLong();
        purgeExpired(now);
        Window updated = windows.merge(key, new Window(now, 1),
                (current, fresh) -> now - current.startedAt() >= WINDOW_MS
                        ? fresh
                        : new Window(current.startedAt(), current.count() + 1));
        return updated.count() <= limit;
    }

    /** Número de claves rastreadas (para pruebas y monitoreo). */
    int trackedKeys() {
        return windows.size();
    }

    private void purgeExpired(long now) {
        long previous = lastPurge.get();
        if (now - previous >= WINDOW_MS && lastPurge.compareAndSet(previous, now)) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt() >= WINDOW_MS);
        }
    }
}
