package com.spendwise.dto.budget;

import java.math.BigDecimal;

/**
 * percentage = round((spent/limit)*100, 1) — 1 decimal place.
 * exceeded   = percentage >= 100.
 */
public record BudgetStatusResponse(
        String id,
        String categoryId,
        String categoryName,
        String categoryColor,
        String categoryIcon,
        int month,
        int year,
        BigDecimal limitAmount,
        BigDecimal spentAmount,
        BigDecimal percentage,
        boolean exceeded
) {}
