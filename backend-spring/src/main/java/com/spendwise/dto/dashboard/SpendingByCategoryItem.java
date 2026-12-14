package com.spendwise.dto.dashboard;

import java.math.BigDecimal;

public record SpendingByCategoryItem(
        String categoryId, String categoryName, String categoryColor,
        String categoryIcon, BigDecimal amount
) {}
