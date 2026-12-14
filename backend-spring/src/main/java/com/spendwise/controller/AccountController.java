package com.spendwise.controller;

import com.spendwise.dto.account.AccountCreateRequest;
import com.spendwise.dto.account.AccountResponse;
import com.spendwise.dto.account.AccountUpdateRequest;
import com.spendwise.entity.User;
import com.spendwise.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @GetMapping({"", "/"})
    public List<AccountResponse> list(@AuthenticationPrincipal User user) {
        return accountService.listAccounts(user.getId());
    }

    @PostMapping({"", "/"})
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(@AuthenticationPrincipal User user,
                                  @Valid @RequestBody AccountCreateRequest req) {
        return accountService.createAccount(user.getId(), req);
    }

    @PutMapping({"/{id}", "/{id}/"})
    public AccountResponse update(@AuthenticationPrincipal User user,
                                  @PathVariable Long id,
                                  @Valid @RequestBody AccountUpdateRequest req) {
        return accountService.updateAccount(user.getId(), id, req);
    }

    @DeleteMapping({"/{id}", "/{id}/"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User user,
                       @PathVariable Long id) {
        accountService.deleteAccount(user.getId(), id);
    }
}
