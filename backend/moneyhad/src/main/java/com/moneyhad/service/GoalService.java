package com.moneyhad.service;

import com.moneyhad.dto.GoalRequest;
import com.moneyhad.dto.GoalResponse;
import com.moneyhad.entity.Expense;
import com.moneyhad.entity.Goal;
import com.moneyhad.entity.User;
import com.moneyhad.repository.ExpenseRepository;
import com.moneyhad.repository.GoalRepository;
import com.moneyhad.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.List;

@Service
public class GoalService {

    private final GoalRepository goalRepository;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;

    public GoalService(
            GoalRepository goalRepository,
            UserRepository userRepository,
            ExpenseRepository expenseRepository) {
        this.goalRepository = goalRepository;
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
    }

    public String saveGoal(GoalRequest request, String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return "User not found";
        }
        if (request.getGoalName() == null || request.getGoalName().isBlank()) {
            throw new IllegalArgumentException("Goal name is required");
        }
        if (request.getTargetAmount() == null || request.getTargetAmount() <= 0) {
            throw new IllegalArgumentException("Target amount must be greater than zero");
        }

        Goal goal = goalRepository.findByUser(user).orElse(new Goal());
        goal.setGoalName(request.getGoalName().trim());
        goal.setTargetAmount(request.getTargetAmount());
        goal.setUser(user);

        goalRepository.save(goal);
        return "Goal Saved Successfully";
    }

    public GoalResponse getGoal(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return null;
        }
        Goal goal = goalRepository.findByUser(user).orElse(null);
        if (goal == null) {
            return null;
        }

        YearMonth currentMonth = YearMonth.now();
        List<Expense> expenses = expenseRepository.findByUser(user);
        double totalExpenses = expenses.stream()
                .filter(e -> e.getAmount() != null && e.getAmount() > 0 && e.getDate() != null)
                .filter(e -> YearMonth.from(e.getDate()).equals(currentMonth))
                .mapToDouble(Expense::getAmount)
                .sum();

        double income = user.getMonthlyIncome() != null ? user.getMonthlyIncome() : 0.0;
        double currentSavings = Math.max(0.0, income - totalExpenses);
        double target = goal.getTargetAmount() != null ? goal.getTargetAmount() : 0.0;
        double progress = target > 0 ? Math.min(100.0, (currentSavings * 100.0) / target) : 0.0;

        return new GoalResponse(goal.getGoalName(), target, currentSavings, progress);
    }

    public String deleteGoal(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return "User not found";
        }
        Goal goal = goalRepository.findByUser(user).orElse(null);
        if (goal == null) {
            return "Goal not found";
        }
        goalRepository.delete(goal);
        return "Goal Deleted Successfully";
    }
}
