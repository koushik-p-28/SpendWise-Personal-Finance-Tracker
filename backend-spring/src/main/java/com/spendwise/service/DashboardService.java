package com.spendwise.service;

import com.spendwise.dto.dashboard.DashboardSummaryResponse;
import com.spendwise.dto.dashboard.SpendingByCategoryItem;
import com.spendwise.dto.dashboard.SpendingOverTimeItem;
import com.spendwise.repository.AlertRepository;
import com.spendwise.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final TransactionRepository transactionRepository;
    private final AlertRepository       alertRepository;

    // ── Summary ───────────────────────────────────────────────

    public DashboardSummaryResponse getSummary(Long userId, int month, int year) {
        Instant start = monthStart(year, month);
        Instant end   = monthEnd(year, month);

        BigDecimal income  = coalesce(transactionRepository
                .sumByUserIdAndTypeAndDateRange(userId, "income",  start, end));
        BigDecimal expense = coalesce(transactionRepository
                .sumByUserIdAndTypeAndDateRange(userId, "expense", start, end));

        long activeAlerts = alertRepository.countByUserIdAndTriggeredAtIsNotNull(userId);

        return new DashboardSummaryResponse(
                month, year,
                income .setScale(2, RoundingMode.HALF_UP),
                expense.setScale(2, RoundingMode.HALF_UP),
                income.subtract(expense).setScale(2, RoundingMode.HALF_UP),
                activeAlerts
        );
    }

    // ── By category (single JOIN+GROUP BY — no N+1) ───────────

    public List<SpendingByCategoryItem> getSpendingByCategory(Long userId, int month, int year) {
        Instant start = monthStart(year, month);
        Instant end   = monthEnd(year, month);

        return transactionRepository.findSpendingByCategory(userId, start, end)
                .stream()
                .map(row -> new SpendingByCategoryItem(
                        String.valueOf(((Number) row[0]).longValue()),
                        (String)     row[1],
                        (String)     row[2],
                        (String)     row[3],
                        ((BigDecimal)row[4]).setScale(2, RoundingMode.HALF_UP)
                ))
                .toList();
    }

    // ── Over time ─────────────────────────────────────────────

    public List<SpendingOverTimeItem> getSpendingOverTime(Long userId, int days) {
        Instant startDate = Instant.now().minus(days, ChronoUnit.DAYS);
        return transactionRepository.findSpendingOverTime(userId, startDate)
                .stream()
                .map(row -> new SpendingOverTimeItem(
                        (String)     row[0],
                        ((BigDecimal)row[1]).setScale(2, RoundingMode.HALF_UP)
                ))
                .toList();
    }

    // ── Helpers ───────────────────────────────────────────────

    static Instant monthStart(int year, int month) {
        return LocalDate.of(year, month, 1)
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant();
    }

    static Instant monthEnd(int year, int month) {
        return LocalDate.of(year, month, 1)
                        .plusMonths(1)
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant();
    }

    static int currentMonth() {
        return ZonedDateTime.now(ZoneOffset.UTC).getMonthValue();
    }

    static int currentYear() {
        return ZonedDateTime.now(ZoneOffset.UTC).getYear();
    }

    private static BigDecimal coalesce(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
