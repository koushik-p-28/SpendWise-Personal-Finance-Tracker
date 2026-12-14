package com.spendwise.dto.category;

import jakarta.validation.constraints.NotBlank;

public record CategoryCreateRequest(
        @NotBlank(message = "Name is required") String name,
        String icon,    // defaults to "📁" in service if null
        String color    // defaults to "#737373" in service if null
) {}
