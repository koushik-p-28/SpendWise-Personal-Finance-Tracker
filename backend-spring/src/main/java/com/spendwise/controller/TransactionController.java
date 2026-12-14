package com.spendwise.controller;

import com.spendwise.dto.transaction.TransactionCreateRequest;
import com.spendwise.dto.transaction.TransactionResponse;
import com.spendwise.dto.transaction.TransactionUpdateRequest;
import com.spendwise.entity.User;
import com.spendwise.service.TransactionService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    @GetMapping({"", "/"})
    public List<TransactionResponse> list(
            @AuthenticationPrincipal User user,
            @RequestParam(name = "start_date", required = false) String startDate,
            @RequestParam(name = "end_date", required = false) String endDate,
            @RequestParam(name = "category_id", required = false) String categoryId,
            @RequestParam(name = "type", required = false) String type,
            @RequestParam(name = "account_id", required = false) String accountId) {

        return transactionService.listTransactions(
                user.getId(), startDate, endDate, categoryId, type, accountId);
    }

    @PostMapping({"", "/"})
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse create(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody TransactionCreateRequest req) {
        return transactionService.createTransaction(user.getId(), req);
    }

    @PutMapping({"/{id}", "/{id}/"})
    public TransactionResponse update(
            @AuthenticationPrincipal User user,
            @PathVariable Long id,
            @Valid @RequestBody TransactionUpdateRequest req) {
        return transactionService.updateTransaction(user.getId(), id, req);
    }

    @DeleteMapping({"/{id}", "/{id}/"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        transactionService.deleteTransaction(user.getId(), id);
    }

    /**
     * GET /transactions/export — CSV download.
     * Content-Type: text/csv; Content-Disposition: attachment; filename=transactions.csv
     */
    @GetMapping({"/export", "/export/"})
    public void export(
            @AuthenticationPrincipal User user,
            @RequestParam(name = "start_date", required = false) String startDate,
            @RequestParam(name = "end_date", required = false) String endDate,
            HttpServletResponse response) throws IOException {

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=transactions.csv");

        try (var writer = response.getWriter()) {
            transactionService.writeCsvExport(user.getId(), startDate, endDate, writer);
        }
    }
}
