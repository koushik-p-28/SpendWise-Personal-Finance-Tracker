package com.spendwise.spec;

import com.spendwise.entity.Transaction;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;

/** JPA Specifications for dynamic transaction filtering (GET /transactions/). */
public final class TransactionSpec {

    private TransactionSpec() {}

    public static Specification<Transaction> forUser(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("userId"), userId);
    }

    public static Specification<Transaction> afterOrEqual(Instant startDate) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("date"), startDate);
    }

    public static Specification<Transaction> beforeOrEqual(Instant endDate) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("date"), endDate);
    }

    public static Specification<Transaction> hasCategory(Long categoryId) {
        return (root, query, cb) -> cb.equal(root.get("categoryId"), categoryId);
    }

    public static Specification<Transaction> hasType(String type) {
        return (root, query, cb) -> cb.equal(root.get("type"), type);
    }

    public static Specification<Transaction> hasAccount(Long accountId) {
        return (root, query, cb) -> cb.equal(root.get("accountId"), accountId);
    }
}
