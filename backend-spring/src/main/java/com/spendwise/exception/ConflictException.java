package com.spendwise.exception;

/** 409 — duplicate budget, or explicit conflict check before a delete. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
