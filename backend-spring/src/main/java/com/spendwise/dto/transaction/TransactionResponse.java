package com.spendwise.dto.transaction;

import java.math.BigDecimal;

/**
 * date and createdAt are ISO-8601 UTC strings (Instant.toString()).
 * Frontend does new Date(txn.date).toLocaleDateString() — must be full ISO-8601.
 */
public record TransactionResponse(
        String id, String userId, String accountId, String categoryId,
        BigDecimal amount, String type, String description,
        String date, String createdAt
) {}
