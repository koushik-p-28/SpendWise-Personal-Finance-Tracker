package com.spendwise.dto.account;

import java.math.BigDecimal;

public record AccountResponse(
        String id, String userId, String name, String type,
        BigDecimal balance, String createdAt
) {}
