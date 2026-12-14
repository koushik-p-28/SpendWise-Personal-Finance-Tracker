package com.spendwise.dto.account;

import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

/** All fields nullable — null means "leave unchanged". */
public record AccountUpdateRequest(
        String name,

        @Pattern(regexp = "^(bank|cash|credit|upi)$",
                 message = "Type must be one of: bank, cash, credit, upi")
        String type,

        BigDecimal balance
) {}
