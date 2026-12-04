package com.rajpolymath.dreamex.common.error;

/** Throw when a request clashes with existing data, e.g. an email already registered (becomes HTTP 409). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
