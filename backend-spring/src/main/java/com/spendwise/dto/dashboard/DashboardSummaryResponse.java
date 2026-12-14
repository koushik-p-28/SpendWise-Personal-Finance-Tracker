package com.spendwise.dto.dashboard;

import java.math.BigDecimal;

/** active_alerts counts ALL-TIME triggered alerts for the user (not month-scoped). */
public record DashboardSummaryResponse(
        int month, int year,
        BigDecimal totalIncome, BigDecimal totalExpense, BigDecimal netBalance,
        long activeAlerts
) {}
