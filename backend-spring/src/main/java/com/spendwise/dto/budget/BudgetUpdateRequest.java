package com.spendwise.dto.budget;

import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/** All fields nullable — null means "leave unchanged". */
public record BudgetUpdateRequest(
        @Positive(message = "limit_amount must be positive")
        BigDecimal limitAmount
) {}
