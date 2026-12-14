package com.spendwise.exception;

/** 404 — resource not found or belongs to another user. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
