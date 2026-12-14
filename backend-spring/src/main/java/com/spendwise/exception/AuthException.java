package com.spendwise.exception;

/** 401 — invalid credentials at login. Distinct from token errors (handled by SecurityConfig entry-point). */
public class AuthException extends RuntimeException {
    public AuthException(String message) {
        super(message);
    }
}
