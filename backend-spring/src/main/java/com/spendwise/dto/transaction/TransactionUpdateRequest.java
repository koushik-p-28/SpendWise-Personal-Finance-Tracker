package com.spendwise.dto.transaction;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/** All fields nullable — null means "leave unchanged". */
public record TransactionUpdateRequest(
        String accountId,
        String categoryId,

        @Positive(message = "Amount must be positive")
        BigDecimal amount,

        @Pattern(regexp = "^(income|expense)$", message = "Type must be income or expense")
        String type,

        String description,
        String date   // ISO-8601, parsed in service
) {}
