package com.spendwise;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestDatabaseGuardTest {

    @Test
    @DisplayName("Accepts database names ending in _test")
    void acceptsTestDatabase() {
        assertDoesNotThrow(() -> TestDatabaseGuard.assertTestDatabaseUrl(
                "jdbc:mysql://localhost:3306/spendwise_test?useSSL=false"));
        assertDoesNotThrow(() -> TestDatabaseGuard.assertTestDatabaseUrl(
                "jdbc:mysql://127.0.0.1:3306/ci_spendwise_test"));
    }

    @Test
    @DisplayName("Fails fast on non-test database names")
    void rejectsNonTestDatabase() {
        IllegalStateException prodEx = assertThrows(IllegalStateException.class, () ->
                TestDatabaseGuard.assertTestDatabaseUrl(
                        "jdbc:mysql://localhost:3306/spendwise?serverTimezone=UTC"));
        assertTrue(prodEx.getMessage().contains("_test"));

        assertThrows(IllegalStateException.class, () ->
                TestDatabaseGuard.assertTestDatabaseUrl("jdbc:mysql://localhost:3306/"));
        assertThrows(IllegalStateException.class, () ->
                TestDatabaseGuard.assertTestDatabaseUrl(null));
    }
}

