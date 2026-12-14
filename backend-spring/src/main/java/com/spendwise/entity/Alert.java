package com.spendwise.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "alerts",
       indexes = {
           @Index(name = "idx_alerts_user_id",   columnList = "user_id"),
           @Index(name = "idx_alerts_budget_id", columnList = "budget_id")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Denormalised for fast count query in dashboard/summary. */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /**
     * FK → budgets(id) ON DELETE CASCADE (enforced by Flyway DDL).
     * When a budget is deleted its alerts are cascade-deleted by MySQL.
     */
    @Column(name = "budget_id", nullable = false)
    private Long budgetId;

    @Column(name = "threshold_pct", nullable = false)
    @Builder.Default
    private int thresholdPct = 90;

    /**
     * NULL  → not yet triggered.
     * non-NULL → triggered_at timestamp; NEVER reset once set.
     */
    @Column(name = "triggered_at")   // nullable
    private Instant triggeredAt;
}
