package com.spendwise.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transactions",
       indexes = {
           @Index(name = "idx_transactions_user_date",     columnList = "user_id, date"),
           @Index(name = "idx_transactions_user_category", columnList = "user_id, category_id"),
           @Index(name = "idx_transactions_account_id",    columnList = "account_id")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    /** Always > 0; stored as DECIMAL(15,2). */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    /** Stored as MySQL ENUM('income','expense') — validated at DTO layer. */
    @Column(nullable = false, length = 10)
    private String type;

    @Column(nullable = false, length = 1000)
    @Builder.Default
    private String description = "";

    /** The logical transaction date (full UTC instant, not just a date). */
    @Column(nullable = false)
    private Instant date;

    @Column(name = "created_at", nullable = false, updatable = false)
    @CreationTimestamp
    private Instant createdAt;
}
