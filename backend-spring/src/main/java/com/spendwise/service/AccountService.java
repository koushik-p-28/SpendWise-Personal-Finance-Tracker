package com.spendwise.service;

import com.spendwise.dto.account.AccountCreateRequest;
import com.spendwise.dto.account.AccountResponse;
import com.spendwise.dto.account.AccountUpdateRequest;
import com.spendwise.entity.Account;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountService {

    private final AccountRepository accountRepository;

    public List<AccountResponse> listAccounts(Long userId) {
        return accountRepository.findByUserId(userId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional
    public AccountResponse createAccount(Long userId, AccountCreateRequest req) {
        Account account = Account.builder()
                .userId(userId)
                .name(req.name())
                .type(req.type())
                .balance(req.balance() != null
                         ? req.balance().setScale(2, java.math.RoundingMode.HALF_UP)
                         : BigDecimal.ZERO)
                .build();
        return toResponse(accountRepository.save(account));
    }

    @Transactional
    public AccountResponse updateAccount(Long userId, Long accountId,
                                         AccountUpdateRequest req) {
        Account account = accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

        if (req.name()    != null) account.setName(req.name());
        if (req.type()    != null) account.setType(req.type());
        if (req.balance() != null) account.setBalance(
                req.balance().setScale(2, java.math.RoundingMode.HALF_UP));

        return toResponse(accountRepository.save(account));
    }

    @Transactional
    public void deleteAccount(Long userId, Long accountId) {
        Account account = accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        // MySQL FK RESTRICT raises DataIntegrityViolationException if transactions exist
        // → caught by GlobalExceptionHandler → 409
        accountRepository.delete(account);
    }

    // ── Mapper ────────────────────────────────────────────────

    AccountResponse toResponse(Account a) {
        return new AccountResponse(
                String.valueOf(a.getId()),
                String.valueOf(a.getUserId()),
                a.getName(), a.getType(),
                a.getBalance(),
                a.getCreatedAt().toString()
        );
    }
}
