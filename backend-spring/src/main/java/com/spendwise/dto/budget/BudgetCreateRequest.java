package com.spendwise.dto.budget;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record BudgetCreateRequest(
        @NotBlank(message = "category_id is required") String categoryId,

        @Min(value = 1, message = "Month must be between 1 and 12")
        @Max(value = 12, message = "Month must be between 1 and 12")
        int month,

        @Min(value = 2000, message = "Year must be 2000 or later")
        int year,

        @NotNull(message = "limit_amount is required")
        @Positive(message = "limit_amount must be positive")
        BigDecimal limitAmount
) {}
