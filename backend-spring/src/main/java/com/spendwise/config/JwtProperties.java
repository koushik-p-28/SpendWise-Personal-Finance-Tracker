package com.spendwise.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.charset.StandardCharsets;

/**
 * JWT configuration.
 * The app REFUSES to start if jwt.secret (i.e. env var JWT_SECRET) is missing,
 * blank, unresolved (${JWT_SECRET}), or shorter than 32 bytes for HS256.
 */
@ConfigurationProperties(prefix = "jwt")
@Validated
public record JwtProperties(
        @NotBlank(message = "JWT_SECRET environment variable must be set — refusing to start without a secret key")
        String secret,

        @Min(1)
        int expirationHours
) {
    public JwtProperties {
        if (secret == null || secret.isBlank() || secret.contains("${")) {
            throw new IllegalStateException(
                    "JWT_SECRET environment variable must be set — refusing to start without a secret key");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET must be at least 32 bytes for HS256 signing");
        }
    }
}
