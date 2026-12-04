package com.rajpolymath.dreamex.common.error;

/** The user is logged in but may not do this (becomes HTTP 403). */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
