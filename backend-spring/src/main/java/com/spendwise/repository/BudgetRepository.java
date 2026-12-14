package com.spendwise.repository;

import com.spendwise.entity.Budget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserId(Long userId);

    List<Budget> findByUserIdAndMonthAndYear(Long userId, int month, int year);

    List<Budget> findByUserIdAndMonth(Long userId, int month);

    List<Budget> findByUserIdAndYear(Long userId, int year);

    Optional<Budget> findByIdAndUserId(Long id, Long userId);

    Optional<Budget> findByUserIdAndCategoryIdAndMonthAndYear(
            Long userId, Long categoryId, int month, int year);

    boolean existsByUserIdAndCategoryIdAndMonthAndYear(
            Long userId, Long categoryId, int month, int year);

    /**
     * Budget status with a single JOIN+GROUP BY — no N+1.
     * Returns Object[] per budget row:
     *   [0]  budget id        (Long / BigInteger)
     *   [1]  category_id      (Long / BigInteger)
     *   [2]  category_name    (String)
     *   [3]  category_color   (String)
     *   [4]  category_icon    (String)
     *   [5]  month            (Integer)
     *   [6]  year             (Integer)
     *   [7]  limit_amount     (BigDecimal)
     *   [8]  spent_amount     (BigDecimal — COALESCE(SUM(...), 0))
     */
    @Query(value = """
        SELECT b.id,
               b.category_id,
               c.name  AS category_name,
               c.color AS category_color,
               c.icon  AS category_icon,
               b.month,
               b.year,
               b.limit_amount,
               COALESCE(SUM(CASE WHEN t.type = 'expense' THEN t.amount ELSE 0 END), 0) AS spent_amount
        FROM budgets b
        JOIN categories c ON c.id = b.category_id
        LEFT JOIN transactions t
               ON t.category_id = b.category_id
              AND t.user_id      = b.user_id
              AND t.type         = 'expense'
              AND MONTH(t.date)  = b.month
              AND YEAR(t.date)   = b.year
        WHERE b.user_id = :userId
          AND b.month   = :month
          AND b.year    = :year
        GROUP BY b.id, b.category_id, c.name, c.color, c.icon,
                 b.month, b.year, b.limit_amount
        """, nativeQuery = true)
    List<Object[]> findBudgetStatusForMonth(
            @Param("userId") Long userId,
            @Param("month")  int  month,
            @Param("year")   int  year
    );
}
