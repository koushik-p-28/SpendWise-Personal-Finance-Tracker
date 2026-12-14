package com.spendwise.exception;

/** 400 — duplicate email, budget already exists, etc. */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
