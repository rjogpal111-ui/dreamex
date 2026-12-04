package com.rajpolymath.dreamex.auth;

/** Wrong email or password (becomes HTTP 401). The message never says which one was wrong. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid email or password");
    }

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
