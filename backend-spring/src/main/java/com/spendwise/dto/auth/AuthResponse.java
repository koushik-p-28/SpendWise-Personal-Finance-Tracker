package com.spendwise.dto.auth;

/** Returned by POST /auth/register and POST /auth/login. token_type is always "bearer". */
public record AuthResponse(String accessToken, String tokenType, UserResponse user) {}
