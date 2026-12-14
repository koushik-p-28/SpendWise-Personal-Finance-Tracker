package com.spendwise.dto.dashboard;

import java.math.BigDecimal;

/** date is "YYYY-MM-DD" string (not full ISO-8601 — matches CSV export format). */
public record SpendingOverTimeItem(String date, BigDecimal amount) {}
