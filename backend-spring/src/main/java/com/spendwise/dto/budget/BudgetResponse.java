package com.spendwise.dto.budget;

import java.math.BigDecimal;

public record BudgetResponse(
        String id, String userId, String categoryId,
        int month, int year, BigDecimal limitAmount
) {}
