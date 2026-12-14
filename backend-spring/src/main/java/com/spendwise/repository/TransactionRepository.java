package com.spendwise.repository;

import com.spendwise.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository
        extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdAndUserId(Long id, Long userId);

    /**
     * Sum of income or expense for a user within a date range — used by dashboard/summary.
     * Returns NULL when no matching rows; callers must coalesce to ZERO.
     */
    @Query("SELECT SUM(t.amount) FROM Transaction t " +
           "WHERE t.userId = :userId AND t.type = :type " +
           "  AND t.date >= :start AND t.date < :end")
    BigDecimal sumByUserIdAndTypeAndDateRange(
            @Param("userId") Long    userId,
            @Param("type")   String  type,
            @Param("start")  Instant start,
            @Param("end")    Instant end
    );

    /**
     * Sum of expenses for a given user / category / month+year.
     * Returns NULL (not 0) when there are no matching rows — callers must handle null.
     * Used for budget-alert checking after every expense write.
     */
    @Query("SELECT SUM(t.amount) FROM Transaction t " +
           "WHERE t.userId = :userId " +
           "  AND t.categoryId = :categoryId " +
           "  AND t.type = 'expense' " +
           "  AND YEAR(t.date)  = :year " +
           "  AND MONTH(t.date) = :month")
    BigDecimal sumExpensesByCategoryAndMonth(
            @Param("userId")     Long userId,
            @Param("categoryId") Long categoryId,
            @Param("month")      int  month,
            @Param("year")       int  year
    );

    /**
     * Spending by category with category JOIN — used by GET /dashboard/by-category.
     * Single query, no N+1. Returns Object[] rows:
     *   [0] category_id  (Long / BigInteger from native SQL)
     *   [1] category_name  (String)
     *   [2] category_color (String)
     *   [3] category_icon  (String)
     *   [4] amount         (BigDecimal)
     */
    @Query(value = """
        SELECT t.category_id,
               c.name  AS category_name,
               c.color AS category_color,
               c.icon  AS category_icon,
               SUM(t.amount) AS amount
        FROM transactions t
        JOIN categories c ON c.id = t.category_id
        WHERE t.user_id = :userId
          AND t.type = 'expense'
          AND t.date >= :startDate
          AND t.date <  :endDate
        GROUP BY t.category_id, c.name, c.color, c.icon
        ORDER BY amount DESC
        """, nativeQuery = true)
    List<Object[]> findSpendingByCategory(
            @Param("userId")    Long    userId,
            @Param("startDate") Instant startDate,
            @Param("endDate")   Instant endDate
    );

    /**
     * Daily expense totals — used by GET /dashboard/over-time.
     * Returns Object[] rows: [0] date (String "YYYY-MM-DD"), [1] amount (BigDecimal).
     */
    @Query(value = """
        SELECT DATE_FORMAT(t.date, '%Y-%m-%d') AS date,
               SUM(t.amount)                   AS amount
        FROM transactions t
        WHERE t.user_id = :userId
          AND t.type = 'expense'
          AND t.date >= :startDate
        GROUP BY DATE_FORMAT(t.date, '%Y-%m-%d')
        ORDER BY date ASC
        """, nativeQuery = true)
    List<Object[]> findSpendingOverTime(
            @Param("userId")    Long    userId,
            @Param("startDate") Instant startDate
    );

    /**
     * All user transactions ordered by date DESC — used for CSV export (max 5000).
     * Service applies any date filters after fetch or via Specification.
     */
    List<Transaction> findByUserIdOrderByDateDesc(Long userId);
}
