package com.moneyhad.controller;

import com.moneyhad.dto.AnalyticsResponse;
import com.moneyhad.dto.ExpenseRequest;
import com.moneyhad.dto.ExpenseResponse;
import com.moneyhad.dto.MonthlyReportResponse;
import com.moneyhad.service.ExpenseService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/expense")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping("/add")
    public String addExpense(
            @RequestBody ExpenseRequest request,
            Authentication authentication) {
        return expenseService.addExpense(request, authentication.getName());
    }

    @GetMapping("/all")
    public List<ExpenseResponse> getExpenses(Authentication authentication) {
        return expenseService.getExpenses(authentication.getName());
    }

    @GetMapping("/analytics")
    public List<AnalyticsResponse> getAnalytics(Authentication authentication) {
        return expenseService.getCategoryWiseAnalytics(authentication.getName());
    }

    @GetMapping("/monthly-report")
    public List<MonthlyReportResponse> getMonthlyReport(Authentication authentication) {
        return expenseService.getMonthlyReport(authentication.getName());
    }

    @DeleteMapping("/delete/{id}")
    public String deleteExpense(
            @PathVariable Long id,
            Authentication authentication) {
        return expenseService.deleteExpense(id, authentication.getName());
    }

    @PutMapping("/update/{id}")
    public String updateExpense(
            @PathVariable Long id,
            @RequestBody ExpenseRequest request,
            Authentication authentication) {
        return expenseService.updateExpense(id, request, authentication.getName());
    }
}
