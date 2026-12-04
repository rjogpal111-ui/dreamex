package com.rajpolymath.dreamex.common.error;

/** A feature is switched off because its settings are missing (becomes HTTP 503). */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
