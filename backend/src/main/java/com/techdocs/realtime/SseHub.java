package com.techdocs.realtime;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.techdocs.config.AppProperties;
import com.techdocs.shared.error.ServiceBusyException;

/**
 * Registro de suscriptores SSE. Difunde a todos los clientes conectados los cambios
 * de estado de los documentos, sin polling.
 */
@Component
public class SseHub {

    static final String EVENT_NAME = "document-status";

    private static final Logger log = LoggerFactory.getLogger(SseHub.class);

    private final Set<SseEmitter> emitters = new CopyOnWriteArraySet<>();
    private final long timeoutMs;
    private final int maxConnections;

    public SseHub(AppProperties properties) {
        this.timeoutMs = properties.sse().timeoutMs();
        this.maxConnections = properties.sse().maxConnections();
    }

    /**
     * Registra un nuevo suscriptor.
     *
     * @return emisor que se devuelve al cliente HTTP
     */
    public SseEmitter subscribe() {
        if (emitters.size() >= maxConnections) {
            throw new ServiceBusyException("Se alcanzó el máximo de conexiones en tiempo real");
        }
        SseEmitter emitter = new SseEmitter(timeoutMs);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(error -> emitters.remove(emitter));
        sendInitial(emitter);
        return emitter;
    }

    /**
     * Difunde un evento a todos los suscriptores activos.
     *
     * @param event evento de cambio de estado
     */
    public void publish(DocumentStatusEvent event) {
        for (SseEmitter emitter : emitters) {
            send(emitter, SseEmitter.event().name(EVENT_NAME).data(event));
        }
    }

    /** Mantiene vivas las conexiones frente a proxies que cierran las inactivas. */
    @Scheduled(fixedDelayString = "${app.sse.heartbeat-ms}")
    public void heartbeat() {
        for (SseEmitter emitter : emitters) {
            send(emitter, SseEmitter.event().comment("ping"));
        }
    }

    public int subscriberCount() {
        return emitters.size();
    }

    private void sendInitial(SseEmitter emitter) {
        send(emitter, SseEmitter.event().comment("connected"));
    }

    private void send(SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException ex) {
            emitters.remove(emitter);
            log.debug("Suscriptor SSE descartado: {}", ex.getMessage());
        }
    }
}
