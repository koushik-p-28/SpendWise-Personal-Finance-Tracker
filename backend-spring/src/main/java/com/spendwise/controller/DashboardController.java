package com.spendwise.controller;

import com.spendwise.dto.dashboard.DashboardSummaryResponse;
import com.spendwise.dto.dashboard.SpendingByCategoryItem;
import com.spendwise.dto.dashboard.SpendingOverTimeItem;
import com.spendwise.entity.User;
import com.spendwise.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping({"/summary", "/summary/"})
    public DashboardSummaryResponse summary(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year) {

        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        int m = month != null ? month : now.getMonthValue();
        int y = year  != null ? year  : now.getYear();
        return dashboardService.getSummary(user.getId(), m, y);
    }

    @GetMapping({"/by-category", "/by-category/"})
    public List<SpendingByCategoryItem> byCategory(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year) {

        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        int m = month != null ? month : now.getMonthValue();
        int y = year  != null ? year  : now.getYear();
        return dashboardService.getSpendingByCategory(user.getId(), m, y);
    }

    @GetMapping({"/over-time", "/over-time/"})
    public List<SpendingOverTimeItem> overTime(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "30") int days) {
        return dashboardService.getSpendingOverTime(user.getId(), days);
    }
}
