package com.techdocs.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.techdocs.TestData;
import com.techdocs.document.domain.DocumentStatus;
import com.techdocs.shared.error.ServiceBusyException;

class SseHubTest {

    private final SseHub hub = new SseHub(TestData.properties());

    @Test
    @DisplayName("Registra suscriptores hasta el máximo configurado")
    void rejectsSubscribersOverLimit() {
        hub.subscribe();
        hub.subscribe();

        assertThat(hub.subscriberCount()).isEqualTo(2);
        assertThatThrownBy(hub::subscribe).isInstanceOf(ServiceBusyException.class);
    }

    @Test
    @DisplayName("Publicar y enviar latidos no falla con suscriptores activos")
    void publishAndHeartbeatDoNotFail() {
        hub.subscribe();

        hub.publish(new DocumentStatusEvent("1", DocumentStatus.INDEXADO, null));
        hub.heartbeat();

        assertThat(hub.subscriberCount()).isEqualTo(1);
    }
}
