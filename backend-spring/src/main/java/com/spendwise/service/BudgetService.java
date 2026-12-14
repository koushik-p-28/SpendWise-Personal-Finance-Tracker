package com.spendwise.service;

import com.spendwise.dto.budget.BudgetCreateRequest;
import com.spendwise.dto.budget.BudgetResponse;
import com.spendwise.dto.budget.BudgetStatusResponse;
import com.spendwise.dto.budget.BudgetUpdateRequest;
import com.spendwise.entity.Alert;
import com.spendwise.entity.Budget;
import com.spendwise.exception.BusinessException;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.AlertRepository;
import com.spendwise.repository.BudgetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final AlertRepository  alertRepository;

    // ── Status (single JOIN+GROUP BY query — no N+1) ─────────

    public List<BudgetStatusResponse> getBudgetStatus(Long userId, int month, int year) {
        return budgetRepository.findBudgetStatusForMonth(userId, month, year)
                .stream().map(this::rowToStatus).toList();
    }

    // ── List ──────────────────────────────────────────────────

    public List<BudgetResponse> listBudgets(Long userId, Integer month, Integer year) {
        List<Budget> budgets;
        if (month == null && year == null) {
            ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
            budgets = budgetRepository.findByUserIdAndMonthAndYear(
                    userId, now.getMonthValue(), now.getYear());
        } else if (month != null && year != null) {
            budgets = budgetRepository.findByUserIdAndMonthAndYear(userId, month, year);
        } else if (month != null) {
            budgets = budgetRepository.findByUserIdAndMonth(userId, month);
        } else {
            budgets = budgetRepository.findByUserIdAndYear(userId, year);
        }
        return budgets.stream().map(this::toResponse).toList();
    }

    // ── Create ────────────────────────────────────────────────

    @Transactional
    public BudgetResponse createBudget(Long userId, BudgetCreateRequest req) {
        Long categoryId = Long.parseLong(req.categoryId());

        if (budgetRepository.existsByUserIdAndCategoryIdAndMonthAndYear(
                userId, categoryId, req.month(), req.year())) {
            throw new BusinessException(
                    "Budget already exists for this category and month");
        }

        Budget budget = Budget.builder()
                .userId(userId)
                .categoryId(categoryId)
                .month(req.month())
                .year(req.year())
                .limitAmount(req.limitAmount().setScale(2, RoundingMode.HALF_UP))
                .build();
        budget = budgetRepository.save(budget);

        // Auto-create alert with threshold_pct=90, triggered_at=null
        alertRepository.save(Alert.builder()
                .userId(userId)
                .budgetId(budget.getId())
                .thresholdPct(90)
                .build());

        return toResponse(budget);
    }

    // ── Update ────────────────────────────────────────────────

    @Transactional
    public BudgetResponse updateBudget(Long userId, Long budgetId, BudgetUpdateRequest req) {
        Budget budget = budgetRepository.findByIdAndUserId(budgetId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));

        if (req.limitAmount() != null) {
            budget.setLimitAmount(req.limitAmount().setScale(2, RoundingMode.HALF_UP));
        }

        return toResponse(budgetRepository.save(budget));
    }

    // ── Delete ────────────────────────────────────────────────

    @Transactional
    public void deleteBudget(Long userId, Long budgetId) {
        Budget budget = budgetRepository.findByIdAndUserId(budgetId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));

        // Alerts are cascade-deleted by MySQL (FK ON DELETE CASCADE),
        // but explicit delete first keeps Hibernate's first-level cache consistent.
        alertRepository.deleteByBudgetId(budget.getId());
        budgetRepository.delete(budget);
    }

    // ── Mappers ───────────────────────────────────────────────

    private BudgetResponse toResponse(Budget b) {
        return new BudgetResponse(
                String.valueOf(b.getId()),
                String.valueOf(b.getUserId()),
                String.valueOf(b.getCategoryId()),
                b.getMonth(), b.getYear(),
                b.getLimitAmount()
        );
    }

    private BudgetStatusResponse rowToStatus(Object[] row) {
        long      id            = ((Number) row[0]).longValue();
        long      categoryId    = ((Number) row[1]).longValue();
        String    categoryName  = (String)     row[2];
        String    categoryColor = (String)     row[3];
        String    categoryIcon  = (String)     row[4];
        int       month         = ((Number) row[5]).intValue();
        int       year          = ((Number) row[6]).intValue();
        BigDecimal limit        = (BigDecimal) row[7];
        BigDecimal spent        = (BigDecimal) row[8];

        BigDecimal percentage = limit.compareTo(BigDecimal.ZERO) > 0
                ? spent.divide(limit, 4, RoundingMode.HALF_UP)
                       .multiply(BigDecimal.valueOf(100))
                       .setScale(1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1);

        boolean exceeded = percentage.compareTo(BigDecimal.valueOf(100)) >= 0;

        return new BudgetStatusResponse(
                String.valueOf(id), String.valueOf(categoryId),
                categoryName, categoryColor, categoryIcon,
                month, year, limit, spent, percentage, exceeded
        );
    }
}
