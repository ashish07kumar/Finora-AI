package com.moneyhad.service;

import com.moneyhad.dto.BudgetPlanResponse;
import com.moneyhad.entity.Budget;
import com.moneyhad.entity.User;
import com.moneyhad.repository.BudgetRepository;
import com.moneyhad.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BudgetService {

    private static final Logger log = LoggerFactory.getLogger(BudgetService.class);

    private final UserRepository userRepository;
    private final BudgetRepository budgetRepository;
    private final ConcurrentHashMap<String, Object> emailLocks = new ConcurrentHashMap<>();

    public BudgetService(
            UserRepository userRepository,
            BudgetRepository budgetRepository) {
        this.userRepository = userRepository;
        this.budgetRepository = budgetRepository;
    }

    /**
     * Pure read-only operation for dashboard loading.
     * Never writes or inserts rows into the budgets table.
     */
    @Transactional(readOnly = true)
    public BudgetPlanResponse getBudgetPlan(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return new BudgetPlanResponse(0.0, 0.0, 0.0, 0.0);
        }

        double income = user.getMonthlyIncome() != null ? user.getMonthlyIncome() : 0.0;
        Budget existing = budgetRepository.findFirstByEmailOrderByIdDesc(email).orElse(null);

        if (existing != null
                && existing.getNeedsBudget() != null
                && existing.getWantsBudget() != null
                && existing.getSavingsTarget() != null) {
            return new BudgetPlanResponse(
                    income,
                    existing.getNeedsBudget(),
                    existing.getWantsBudget(),
                    existing.getSavingsTarget());
        }

        return new BudgetPlanResponse(
                income,
                income * 0.50,
                income * 0.30,
                income * 0.20);
    }

    /**
     * Backward-compatible idempotent method for GET /api/budget/generate.
     * Returns existing matching budget without writing; otherwise performs an
     * upsert.
     */
    public BudgetPlanResponse generateBudget(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return new BudgetPlanResponse(0.0, 0.0, 0.0, 0.0);
        }

        double income = user.getMonthlyIncome() != null ? user.getMonthlyIncome() : 0.0;
        double needs = income * 0.50;
        double wants = income * 0.30;
        double savings = income * 0.20;

        Budget existing = budgetRepository.findFirstByEmailOrderByIdDesc(email).orElse(null);
        if (existing != null
                && Objects.equals(existing.getNeedsBudget(), needs)
                && Objects.equals(existing.getWantsBudget(), wants)
                && Objects.equals(existing.getSavingsTarget(), savings)) {
            return new BudgetPlanResponse(income, needs, wants, savings);
        }

        return upsertBudget(email);
    }

    /**
     * Explicit update-or-create (upsert) operation ensuring at most one active
     * budget
     * per user, safe under concurrent requests.
     */
    @Transactional
    public BudgetPlanResponse upsertBudget(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return new BudgetPlanResponse(0.0, 0.0, 0.0, 0.0);
        }

        double income = user.getMonthlyIncome() != null ? user.getMonthlyIncome() : 0.0;
        double needs = income * 0.50;
        double wants = income * 0.30;
        double savings = income * 0.20;

        Object lock = emailLocks.computeIfAbsent(email, k -> new Object());
        synchronized (lock) {
            Budget budget = budgetRepository.findFirstByEmailOrderByIdDesc(email).orElseGet(Budget::new);
            budget.setEmail(email);
            budget.setNeedsBudget(needs);
            budget.setWantsBudget(wants);
            budget.setSavingsTarget(savings);

            try {
                budgetRepository.save(budget);
            } catch (DataIntegrityViolationException ex) {
                // Concurrent insert hit unique constraint; re-read and update the winning row
                log.warn("Concurrent budget insert detected; retrying as update.");
                Budget concurrent = budgetRepository.findFirstByEmailOrderByIdDesc(email).orElse(null);
                if (concurrent != null) {
                    concurrent.setNeedsBudget(needs);
                    concurrent.setWantsBudget(wants);
                    concurrent.setSavingsTarget(savings);
                    budgetRepository.save(concurrent);
                }
            }
        }

        return new BudgetPlanResponse(income, needs, wants, savings);
    }
}
