package com.spendwise.dto.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

public record AccountCreateRequest(
        @NotBlank(message = "Name is required") String name,

        @NotNull(message = "Type is required")
        @Pattern(regexp = "^(bank|cash|credit|upi)$",
                 message = "Type must be one of: bank, cash, credit, upi")
        String type,

        BigDecimal balance   // optional; defaults to 0.00 in service
) {}
