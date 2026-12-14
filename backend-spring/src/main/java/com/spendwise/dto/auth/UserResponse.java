package com.spendwise.dto.auth;

/** Returned for /auth/me and nested inside AuthResponse. id is String per spec. */
public record UserResponse(String id, String email, String name, String createdAt) {}
