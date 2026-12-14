package com.spendwise.dto;

/** The ONLY error body shape used throughout the API. JSON: {"detail": "<string>"}. */
public record ErrorResponse(String detail) {}
