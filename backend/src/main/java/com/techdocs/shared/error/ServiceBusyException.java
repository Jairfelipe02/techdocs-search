package com.techdocs.shared.error;

/** El servicio alcanzó un límite de capacidad (HTTP 503). */
public class ServiceBusyException extends RuntimeException {

    public ServiceBusyException(String message) {
        super(message);
    }
}
