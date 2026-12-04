package com.techdocs.realtime;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Endpoint de suscripción a eventos en tiempo real (Server-Sent Events). */
@RestController
@RequestMapping("/api/v1/events")
public class EventsController {

    private final SseHub hub;

    public EventsController(SseHub hub) {
        this.hub = hub;
    }

    /** Abre un stream SSE con los cambios de estado de documentos. */
    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return hub.subscribe();
    }
}
