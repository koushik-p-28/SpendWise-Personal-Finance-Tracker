package com.spendwise.repository;

import com.spendwise.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface AlertRepository extends JpaRepository<Alert, Long> {

    List<Alert> findByBudgetId(Long budgetId);

    List<Alert> findByUserIdAndTriggeredAtIsNotNull(Long userId);

    /**
     * Count of alerts ever triggered for a user — used in dashboard/summary.active_alerts.
     * Alerts are never reset, so this is a running total.
     */
    long countByUserIdAndTriggeredAtIsNotNull(Long userId);

    /**
     * Called when a budget is deleted (before the row is removed so FK is still valid).
     * In practice MySQL also CASCADE-deletes these, but explicit delete is clearer.
     */
    @Transactional
    void deleteByBudgetId(Long budgetId);
}
