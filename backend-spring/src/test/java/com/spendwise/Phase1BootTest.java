package com.spendwise;

import com.spendwise.entity.Category;
import com.spendwise.repository.CategoryRepository;
import com.spendwise.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Phase 1 gate — verifies the Spring context starts cleanly,
 * Flyway V1+V2 migrations apply, and system categories are seeded.
 *
 * Uses local MySQL or CI MySQL 8 service container via TEST_DB_* env vars (see test/resources/application.yml).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class Phase1BootTest {

    @Autowired private CategoryRepository categoryRepository;
    @Autowired private UserRepository userRepository;

    @Test
    @DisplayName("Spring context loads — all beans wired, Flyway V1+V2 applied")
    void contextLoads() {
        assertNotNull(categoryRepository, "CategoryRepository must be present");
        assertNotNull(userRepository,     "UserRepository must be present");
    }

    @Test
    @DisplayName("Flyway V1 — users table exists and is queryable")
    void usersTableExists() {
        assertDoesNotThrow(() -> userRepository.count(),
                "users table must exist after V1 migration");
    }

    @Test
    @DisplayName("Flyway V2 — exactly 10 system categories (user_id IS NULL)")
    void systemCategoriesSeeded() {
        long count = categoryRepository.countByUserIdIsNull();
        assertEquals(10, count,
                "V2 must seed exactly 10 system categories; found " + count);
    }

    @Test
    @DisplayName("Flyway V2 — system category names match original Python seed")
    void systemCategoryNamesCorrect() {
        List<String> names = categoryRepository
                .findByUserIdIsNullOrUserId(-1L)
                .stream()
                .filter(c -> c.getUserId() == null)
                .map(Category::getName)
                .toList();

        List<String> expected = List.of(
                "Food & Dining", "Transportation", "Shopping", "Entertainment",
                "Bills & Utilities", "Health", "Education",
                "Salary", "Freelance", "Other"
        );
        expected.forEach(name ->
                assertTrue(names.contains(name), "Missing category: " + name));
    }
}
