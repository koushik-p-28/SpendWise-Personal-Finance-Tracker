package com.spendwise.exception;

/** 403 — attempt to edit/delete a system category or another user's resource. */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
