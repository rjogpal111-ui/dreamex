package com.rajpolymath.dreamex.common.error;

/** The request makes no sense for this server (becomes HTTP 400). */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
