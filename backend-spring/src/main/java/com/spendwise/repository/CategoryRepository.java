package com.spendwise.repository;

import com.spendwise.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    /**
     * Returns system categories (user_id IS NULL) UNION user's custom categories.
     * Used for GET /categories/ — every authenticated user sees all system + their own.
     */
    List<Category> findByUserIdIsNullOrUserId(Long userId);

    Optional<Category> findByIdAndUserId(Long id, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);

    /** Used by Phase 1 boot test to verify Flyway V2 seeded exactly 10 system categories. */
    long countByUserIdIsNull();
}
