package com.spendwise.service;

import com.spendwise.dto.transaction.TransactionCreateRequest;
import com.spendwise.dto.transaction.TransactionResponse;
import com.spendwise.dto.transaction.TransactionUpdateRequest;
import com.spendwise.entity.Account;
import com.spendwise.entity.Alert;
import com.spendwise.entity.Category;
import com.spendwise.entity.Transaction;
import com.spendwise.exception.BusinessException;
import com.spendwise.exception.ForbiddenException;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.AccountRepository;
import com.spendwise.repository.AlertRepository;
import com.spendwise.repository.BudgetRepository;
import com.spendwise.repository.CategoryRepository;
import com.spendwise.repository.TransactionRepository;
import com.spendwise.spec.TransactionSpec;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TransactionService {

    private static final int LIST_LIMIT   = 500;
    private static final int EXPORT_LIMIT = 5000;

    private final TransactionRepository transactionRepository;
    private final AccountRepository     accountRepository;
    private final CategoryRepository    categoryRepository;
    private final BudgetRepository      budgetRepository;
    private final AlertRepository       alertRepository;

    // ── List (with optional filters) ─────────────────────────

    public List<TransactionResponse> listTransactions(
            Long userId,
            String startDate, String endDate,
            String categoryId, String type, String accountId) {

        Specification<Transaction> spec = Specification.where(TransactionSpec.forUser(userId));

        if (startDate  != null) spec = spec.and(TransactionSpec.afterOrEqual(parseIsoInstant(startDate)));
        if (endDate    != null) spec = spec.and(TransactionSpec.beforeOrEqual(parseIsoInstant(endDate)));
        if (categoryId != null) spec = spec.and(TransactionSpec.hasCategory(Long.parseLong(categoryId)));
        if (type       != null) spec = spec.and(TransactionSpec.hasType(type));
        if (accountId  != null) spec = spec.and(TransactionSpec.hasAccount(Long.parseLong(accountId)));

        var pageable = PageRequest.of(0, LIST_LIMIT, Sort.by("date").descending());
        return transactionRepository.findAll(spec, pageable)
                .getContent().stream().map(this::toResponse).toList();
    }

    // ── Create ────────────────────────────────────────────────

    @Transactional
    public TransactionResponse createTransaction(Long userId, TransactionCreateRequest req) {
        // Bug-fix: verify account belongs to authenticated user
        Account account = accountRepository
                .findByIdAndUserId(Long.parseLong(req.accountId()), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

        Transaction txn = Transaction.builder()
                .userId(userId)
                .accountId(account.getId())
                .categoryId(Long.parseLong(req.categoryId()))
                .amount(req.amount().setScale(2, RoundingMode.HALF_UP))
                .type(req.type())
                .description(req.description() != null ? req.description() : "")
                .date(parseIsoInstant(req.date()))
                .build();
        txn = transactionRepository.save(txn);

        // Atomic balance update
        applyBalanceDelta(account, txn.getType(), txn.getAmount());

        // Budget alert check for expenses
        if ("expense".equals(txn.getType())) {
            checkAndTriggerAlerts(userId, txn.getCategoryId(), txn.getDate());
        }

        return toResponse(txn);
    }

    // ── Update ────────────────────────────────────────────────

    @Transactional
    public TransactionResponse updateTransaction(Long userId, Long txnId,
                                                 TransactionUpdateRequest req) {
        Transaction txn = transactionRepository.findByIdAndUserId(txnId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));

        // Bug-fix: verify new account_id ownership
        Long newAccountId = null;
        if (req.accountId() != null) {
            newAccountId = Long.parseLong(req.accountId());
            if (!accountRepository.existsByIdAndUserId(newAccountId, userId)) {
                throw new ResourceNotFoundException("Account not found");
            }
        }

        // Bug-fix: verify new category is owned by user or is a system category
        if (req.categoryId() != null) {
            Long newCatId = Long.parseLong(req.categoryId());
            Category cat = categoryRepository.findById(newCatId)
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
            if (cat.getUserId() != null && !cat.getUserId().equals(userId)) {
                throw new ForbiddenException("Cannot use this category");
            }
        }

        // ── Balance recalculation ─────────────────────────────
        boolean amountChanging  = req.amount() != null;
        boolean typeChanging    = req.type()   != null;
        boolean accountChanging = newAccountId != null && !newAccountId.equals(txn.getAccountId());

        if (amountChanging || typeChanging || accountChanging) {
            BigDecimal newAmount = amountChanging
                    ? req.amount().setScale(2, RoundingMode.HALF_UP)
                    : txn.getAmount();
            String newType = typeChanging ? req.type() : txn.getType();

            // Step 1: reverse the old effect on the old account
            BigDecimal oldEffect = effectOf(txn.getType(), txn.getAmount());
            Account oldAccount = accountRepository.findById(txn.getAccountId()).orElseThrow();
            oldAccount.setBalance(oldAccount.getBalance().subtract(oldEffect)
                    .setScale(2, RoundingMode.HALF_UP));
            accountRepository.save(oldAccount);

            // Step 2: apply new effect to the (possibly different) account
            BigDecimal newEffect = effectOf(newType, newAmount);
            if (accountChanging) {
                Account newAccount = accountRepository.findById(newAccountId).orElseThrow();
                newAccount.setBalance(newAccount.getBalance().add(newEffect)
                        .setScale(2, RoundingMode.HALF_UP));
                accountRepository.save(newAccount);
            } else {
                // Same account — add the net difference to what we already saved
                oldAccount.setBalance(oldAccount.getBalance().add(newEffect)
                        .setScale(2, RoundingMode.HALF_UP));
                accountRepository.save(oldAccount);
            }
        }

        // ── Apply field updates ────────────────────────────────
        if (req.accountId()  != null) txn.setAccountId(Long.parseLong(req.accountId()));
        if (req.categoryId() != null) txn.setCategoryId(Long.parseLong(req.categoryId()));
        if (req.amount()     != null) txn.setAmount(req.amount().setScale(2, RoundingMode.HALF_UP));
        if (req.type()       != null) txn.setType(req.type());
        if (req.description()!= null) txn.setDescription(req.description());
        if (req.date()       != null) txn.setDate(parseIsoInstant(req.date()));
        txn = transactionRepository.save(txn);

        // Re-run alert check for the resulting expense category+month
        if ("expense".equals(txn.getType())) {
            checkAndTriggerAlerts(userId, txn.getCategoryId(), txn.getDate());
        }

        return toResponse(txn);
    }

    // ── Delete ────────────────────────────────────────────────

    @Transactional
    public void deleteTransaction(Long userId, Long txnId) {
        Transaction txn = transactionRepository.findByIdAndUserId(txnId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));

        // Reverse balance effect (atomic with delete)
        Account account = accountRepository.findById(txn.getAccountId()).orElseThrow();
        BigDecimal effect = effectOf(txn.getType(), txn.getAmount());
        account.setBalance(account.getBalance().subtract(effect)
                .setScale(2, RoundingMode.HALF_UP));
        accountRepository.save(account);

        transactionRepository.delete(txn);
    }

    // ── CSV Export ────────────────────────────────────────────

    public void writeCsvExport(Long userId, String startDate, String endDate,
                               PrintWriter writer) throws IOException {
        Specification<Transaction> spec = Specification.where(TransactionSpec.forUser(userId));
        if (startDate != null) spec = spec.and(TransactionSpec.afterOrEqual(parseIsoInstant(startDate)));
        if (endDate   != null) spec = spec.and(TransactionSpec.beforeOrEqual(parseIsoInstant(endDate)));

        var pageable = PageRequest.of(0, EXPORT_LIMIT, Sort.by("date").descending());
        List<Transaction> txns = transactionRepository.findAll(spec, pageable).getContent();

        // Batch-fetch category and account names to avoid N+1
        Map<Long, String> categoryNames = categoryRepository
                .findAllById(txns.stream().map(Transaction::getCategoryId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(c -> c.getId(), c -> c.getName()));

        Map<Long, String> accountNames = accountRepository
                .findAllById(txns.stream().map(Transaction::getAccountId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(a -> a.getId(), a -> a.getName()));

        writer.println("Date,Type,Category,Account,Amount,Description");
        for (Transaction t : txns) {
            String date     = t.getDate().atZone(ZoneOffset.UTC).toLocalDate().toString();
            String category = categoryNames.getOrDefault(t.getCategoryId(), "Unknown");
            String account  = accountNames.getOrDefault(t.getAccountId(),   "Unknown");
            String desc     = t.getDescription().replace("\"", "\"\"");
            writer.printf("\"%s\",\"%s\",\"%s\",\"%s\",%.2f,\"%s\"%n",
                    date, t.getType(), category, account, t.getAmount(), desc);
        }
        writer.flush();
    }

    // ── Helpers ───────────────────────────────────────────────

    /** Parse ISO-8601 instant, offset datetime, local datetime, or YYYY-MM-DD as UTC. */
    private static Instant parseIsoInstant(String raw) {
        try {
            return Instant.parse(raw);
        } catch (DateTimeParseException ignored) {}
        try {
            return OffsetDateTime.parse(raw).toInstant();
        } catch (DateTimeParseException ignored) {}
        try {
            return LocalDateTime.parse(raw).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException ignored) {}
        try {
            return LocalDate.parse(raw).atStartOfDay(ZoneOffset.UTC).toInstant();
        } catch (DateTimeParseException ex) {
            throw new BusinessException("Invalid ISO-8601 date format: " + raw);
        }
    }

    /** +amount for income, -amount for expense. */
    private static BigDecimal effectOf(String type, BigDecimal amount) {
        return "income".equals(type) ? amount : amount.negate();
    }

    private void applyBalanceDelta(Account account, String type, BigDecimal amount) {
        account.setBalance(account.getBalance()
                .add(effectOf(type, amount))
                .setScale(2, RoundingMode.HALF_UP));
        accountRepository.save(account);
    }

    /**
     * Triggered after every expense write (create or update).
     * Finds the budget for the category+month+year and sets triggered_at on
     * any untriggered alert whose threshold is now exceeded.
     * triggered_at is NEVER reset once set.
     */
    private void checkAndTriggerAlerts(Long userId, Long categoryId, Instant date) {
        int month = date.atZone(ZoneOffset.UTC).getMonthValue();
        int year  = date.atZone(ZoneOffset.UTC).getYear();

        budgetRepository
                .findByUserIdAndCategoryIdAndMonthAndYear(userId, categoryId, month, year)
                .ifPresent(budget -> {
                    BigDecimal spent = transactionRepository
                            .sumExpensesByCategoryAndMonth(userId, categoryId, month, year);
                    if (spent == null) return;

                    List<Alert> alerts = alertRepository.findByBudgetId(budget.getId());
                    for (Alert alert : alerts) {
                        if (alert.getTriggeredAt() != null) continue; // never reset

                        BigDecimal threshold = budget.getLimitAmount()
                                .multiply(BigDecimal.valueOf(alert.getThresholdPct()))
                                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

                        if (spent.compareTo(threshold) >= 0) {
                            alert.setTriggeredAt(Instant.now());
                            alertRepository.save(alert);
                        }
                    }
                });
    }

    // ── Mapper ────────────────────────────────────────────────

    TransactionResponse toResponse(Transaction t) {
        return new TransactionResponse(
                String.valueOf(t.getId()),
                String.valueOf(t.getUserId()),
                String.valueOf(t.getAccountId()),
                String.valueOf(t.getCategoryId()),
                t.getAmount(), t.getType(), t.getDescription(),
                t.getDate().toString(),
                t.getCreatedAt().toString()
        );
    }
}
