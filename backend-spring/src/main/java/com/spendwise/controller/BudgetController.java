package com.spendwise.controller;

import com.spendwise.dto.budget.BudgetCreateRequest;
import com.spendwise.dto.budget.BudgetResponse;
import com.spendwise.dto.budget.BudgetStatusResponse;
import com.spendwise.dto.budget.BudgetUpdateRequest;
import com.spendwise.entity.User;
import com.spendwise.service.BudgetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

@RestController
@RequestMapping("/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping({"/status", "/status/"})
    public List<BudgetStatusResponse> status(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year) {

        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        int m = month != null ? month : now.getMonthValue();
        int y = year  != null ? year  : now.getYear();
        return budgetService.getBudgetStatus(user.getId(), m, y);
    }

    @GetMapping({"", "/"})
    public List<BudgetResponse> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year) {
        return budgetService.listBudgets(user.getId(), month, year);
    }

    @PostMapping({"", "/"})
    @ResponseStatus(HttpStatus.CREATED)
    public BudgetResponse create(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody BudgetCreateRequest req) {
        return budgetService.createBudget(user.getId(), req);
    }

    @PutMapping({"/{id}", "/{id}/"})
    public BudgetResponse update(
            @AuthenticationPrincipal User user,
            @PathVariable Long id,
            @Valid @RequestBody BudgetUpdateRequest req) {
        return budgetService.updateBudget(user.getId(), id, req);
    }

    @DeleteMapping({"/{id}", "/{id}/"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        budgetService.deleteBudget(user.getId(), id);
    }
}
