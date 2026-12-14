package com.spendwise.dto.transaction;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record TransactionCreateRequest(
        @NotBlank(message = "account_id is required") String accountId,

        @NotBlank(message = "category_id is required") String categoryId,

        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be positive")
        BigDecimal amount,

        @NotBlank(message = "Type is required")
        @Pattern(regexp = "^(income|expense)$", message = "Type must be income or expense")
        String type,

        String description,   // optional; defaults to "" in service

        @NotBlank(message = "Date is required") String date  // ISO-8601, parsed in service
) {}
