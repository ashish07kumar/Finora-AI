package com.moneyhad.service;

import com.moneyhad.dto.AnalyticsResponse;
import com.moneyhad.dto.ExpenseRequest;
import com.moneyhad.dto.ExpenseResponse;
import com.moneyhad.dto.MonthlyReportResponse;
import com.moneyhad.entity.Expense;
import com.moneyhad.entity.User;
import com.moneyhad.repository.ExpenseRepository;
import com.moneyhad.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Month;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final AiInsightsService aiInsightsService;

    @Autowired
    public ExpenseService(
            ExpenseRepository expenseRepository,
            UserRepository userRepository,
            AiInsightsService aiInsightsService) {
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.aiInsightsService = aiInsightsService;
    }

    public String addExpense(ExpenseRequest request, String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return "User not found";
        }
        if (request.getAmount() == null || request.getAmount() <= 0) {
            throw new IllegalArgumentException("Expense amount must be greater than zero");
        }

        Expense expense = new Expense();
        expense.setUser(user);
        expense.setCategory(request.getCategory());
        expense.setAmount(request.getAmount());
        expense.setDescription(request.getDescription());
        expense.setDate(LocalDate.now());

        expenseRepository.save(expense);
        if (aiInsightsService != null) {
            aiInsightsService.evictCache(email);
        }
        return "Expense Added Successfully";
    }

    public List<ExpenseResponse> getExpenses(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return List.of();
        }

        return expenseRepository.findByUser(user).stream()
                .map(expense -> new ExpenseResponse(
                        expense.getId(),
                        expense.getCategory(),
                        expense.getAmount(),
                        expense.getDescription(),
                        expense.getDate()
                ))
                .toList();
    }

    public List<AnalyticsResponse> getCategoryWiseAnalytics(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return List.of();
        }

        Map<String, Double> categoryTotals = expenseRepository.findByUser(user).stream()
                .filter(expense -> expense.getAmount() != null && expense.getCategory() != null)
                .collect(Collectors.groupingBy(
                        Expense::getCategory,
                        Collectors.summingDouble(Expense::getAmount)
                ));

        return categoryTotals.entrySet().stream()
                .map(entry -> new AnalyticsResponse(entry.getKey(), entry.getValue()))
                .toList();
    }

    public List<MonthlyReportResponse> getMonthlyReport(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return List.of();
        }

        Map<Month, Double> monthlyTotals = expenseRepository.findByUser(user).stream()
                .filter(expense -> expense.getAmount() != null && expense.getDate() != null)
                .collect(Collectors.groupingBy(
                        expense -> expense.getDate().getMonth(),
                        Collectors.summingDouble(Expense::getAmount)
                ));

        return monthlyTotals.entrySet().stream()
                .map(entry -> new MonthlyReportResponse(entry.getKey().toString(), entry.getValue()))
                .toList();
    }

    public String deleteExpense(Long id, String email) {
        Expense expense = expenseRepository.findById(id).orElse(null);
        if (expense == null) {
            return "Expense not found";
        }
        if (expense.getUser() == null || !expense.getUser().getEmail().equals(email)) {
            throw new SecurityException("You are not authorized to delete this expense");
        }
        expenseRepository.deleteById(id);
        if (aiInsightsService != null) {
            aiInsightsService.evictCache(email);
        }
        return "Expense Deleted Successfully";
    }

    public String updateExpense(Long id, ExpenseRequest request, String email) {
        Expense expense = expenseRepository.findById(id).orElse(null);
        if (expense == null) {
            return "Expense not found";
        }
        if (expense.getUser() == null || !expense.getUser().getEmail().equals(email)) {
            throw new SecurityException("You are not authorized to update this expense");
        }
        if (request.getAmount() == null || request.getAmount() <= 0) {
            throw new IllegalArgumentException("Expense amount must be greater than zero");
        }

        expense.setCategory(request.getCategory());
        expense.setAmount(request.getAmount());
        expense.setDescription(request.getDescription());

        expenseRepository.save(expense);
        if (aiInsightsService != null) {
            aiInsightsService.evictCache(email);
        }
        return "Expense Updated Successfully";
    }
}
