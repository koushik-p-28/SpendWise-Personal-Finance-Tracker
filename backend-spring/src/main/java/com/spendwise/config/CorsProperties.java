package com.spendwise.config;

import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * CORS configuration.
 * ALLOWED_ORIGINS env var is comma-separated; Spring Boot binds it to List<String> automatically.
 * Example: ALLOWED_ORIGINS=http://localhost:5173,https://myapp.com
 */
@ConfigurationProperties(prefix = "cors")
@Validated
public record CorsProperties(
        @NotEmpty
        List<String> allowedOrigins
) {}
