package com.spendwise.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "budgets",
       uniqueConstraints = @UniqueConstraint(
               name = "uk_budgets_user_category_month_year",
               columnNames = {"user_id", "category_id", "month", "year"}
       ))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    /** Calendar month 1–12. Stored as MySQL TINYINT. */
    @Column(nullable = false)
    private int month;

    /** Four-digit year ≥ 2000. Stored as MySQL SMALLINT. */
    @Column(nullable = false)
    private int year;

    @Column(name = "limit_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal limitAmount;
}
