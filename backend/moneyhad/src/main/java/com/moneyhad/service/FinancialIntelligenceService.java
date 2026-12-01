package com.moneyhad.service;

import com.moneyhad.dto.FinancialIntelligenceResponse;
import com.moneyhad.dto.FinancialIntelligenceResponse.ExpenseAnomaly;
import com.moneyhad.dto.FinancialIntelligenceResponse.Forecast;
import com.moneyhad.dto.FinancialIntelligenceResponse.HealthScoreBreakdown;
import com.moneyhad.dto.FinancialIntelligenceResponse.SmartAlert;
import com.moneyhad.entity.Expense;
import com.moneyhad.entity.Goal;
import com.moneyhad.entity.User;
import com.moneyhad.repository.ExpenseRepository;
import com.moneyhad.repository.GoalRepository;
import com.moneyhad.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Deterministic Java financial intelligence:
 *  - Smart spending alerts
 *  - Statistical expense anomaly detection (category mean + std-dev, >=3 records required)
 *  - Statistical month-end forecasting (explicitly labeled as estimates)
 *  - Transparent financial health score breakdown
 */
@Service
public class FinancialIntelligenceService {

    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final GoalRepository goalRepository;

    public FinancialIntelligenceService(
            UserRepository userRepository,
            ExpenseRepository expenseRepository,
            GoalRepository goalRepository) {
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
        this.goalRepository = goalRepository;
    }

    public FinancialIntelligenceResponse analyze(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return FinancialIntelligenceResponse.builder()
                    .alerts(Collections.emptyList())
                    .anomalies(Collections.emptyList())
                    .forecast(Forecast.builder().sufficientData(false).methodology("User not found").build())
                    .healthScore(HealthScoreBreakdown.builder().limitedAssessment(true).rating("Unavailable").build())
                    .build();
        }

        List<Expense> allExpenses = expenseRepository.findByUser(user);
        if (allExpenses == null) allExpenses = Collections.emptyList();

        YearMonth currentMonth = YearMonth.now();
        YearMonth previousMonth = currentMonth.minusMonths(1);
        LocalDate today = LocalDate.now();

        double income = user.getMonthlyIncome() != null ? Math.max(0.0, user.getMonthlyIncome()) : 0.0;
        double currentSpent = sumForMonth(allExpenses, currentMonth);
        double previousSpent = sumForMonth(allExpenses, previousMonth);
        double remaining = income - currentSpent;

        Goal goal = goalRepository.findByUser(user).orElse(null);

        List<SmartAlert> alerts = buildAlerts(income, currentSpent, previousSpent, remaining, goal, today);
        List<ExpenseAnomaly> anomalies = detectAnomalies(allExpenses, currentMonth);
        Forecast forecast = buildForecast(income, currentSpent, allExpenses, goal, currentMonth, today);
        HealthScoreBreakdown health = computeHealthScore(income, currentSpent, goal);

        return FinancialIntelligenceResponse.builder()
                .alerts(alerts)
                .anomalies(anomalies)
                .forecast(forecast)
                .healthScore(health)
                .build();
    }

    private double sumForMonth(List<Expense> expenses, YearMonth ym) {
        return expenses.stream()
                .filter(e -> e.getAmount() != null && e.getAmount() > 0 && e.getDate() != null)
                .filter(e -> YearMonth.from(e.getDate()).equals(ym))
                .map(e -> BigDecimal.valueOf(e.getAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private List<SmartAlert> buildAlerts(
            double income, double currentSpent, double previousSpent,
            double remaining, Goal goal, LocalDate today) {
        List<SmartAlert> alerts = new ArrayList<>();
        String dateStr = today.toString();

        if (income > 0 && remaining < 0) {
            alerts.add(SmartAlert.builder()
                    .id("NEGATIVE_BALANCE")
                    .severity("HIGH")
                    .title("Expenses Exceeded Monthly Income")
                    .description("Your current month expenses exceed your monthly income by ₹" + fmt(Math.abs(remaining)) + ".")
                    .amount(Math.abs(remaining))
                    .date(dateStr)
                    .recommendedAction("Freeze non-essential spending and review your top categories immediately.")
                    .build());
        } else if (income > 0 && currentSpent >= income * 0.80) {
            double pct = Math.round((currentSpent / income) * 100.0);
            alerts.add(SmartAlert.builder()
                    .id("HIGH_BUDGET_UTILIZATION")
                    .severity("HIGH")
                    .title("Budget Utilization Above 80%")
                    .description("You have used " + pct + "% (₹" + fmt(currentSpent) + ") of your ₹" + fmt(income) + " monthly income.")
                    .amount(currentSpent)
                    .date(dateStr)
                    .recommendedAction("Limit discretionary purchases for the rest of the month.")
                    .build());
        } else if (income > 0 && currentSpent >= income * 0.65) {
            alerts.add(SmartAlert.builder()
                    .id("MODERATE_BUDGET_UTILIZATION")
                    .severity("MEDIUM")
                    .title("Approaching 70% of Monthly Income")
                    .description("You have spent ₹" + fmt(currentSpent) + " out of ₹" + fmt(income) + " so far this month.")
                    .amount(currentSpent)
                    .date(dateStr)
                    .recommendedAction("Keep an eye on discretionary categories to protect your 20% savings target.")
                    .build());
        }

        if (previousSpent > 0 && currentSpent > previousSpent * 1.20) {
            double incPct = Math.round(((currentSpent - previousSpent) / previousSpent) * 100.0);
            alerts.add(SmartAlert.builder()
                    .id("MOM_SPENDING_SPIKE")
                    .severity("MEDIUM")
                    .title("Spending Up " + incPct + "% vs Last Month")
                    .description("Current month spending (₹" + fmt(currentSpent) + ") is higher than last month (₹" + fmt(previousSpent) + ").")
                    .amount(currentSpent - previousSpent)
                    .date(dateStr)
                    .recommendedAction("Compare category totals in Analytics to see where the increase occurred.")
                    .build());
        }

        if (income > 0 && remaining < income * 0.20 && remaining >= 0) {
            alerts.add(SmartAlert.builder()
                    .id("SAVINGS_TARGET_SHORTFALL")
                    .severity("INFO")
                    .title("Below 20% Savings Target")
                    .description("Remaining balance (₹" + fmt(remaining) + ") is below the recommended 20% savings target (₹" + fmt(income * 0.20) + ").")
                    .amount(income * 0.20 - remaining)
                    .date(dateStr)
                    .recommendedAction("Review recurring or discretionary expenses to free up monthly savings.")
                    .build());
        }

        if (goal != null && goal.getTargetAmount() != null && goal.getTargetAmount() > 0 && remaining > 0) {
            double pct = Math.min(100.0, Math.round((remaining * 1000.0) / goal.getTargetAmount()) / 10.0);
            if (pct >= 80.0 && pct < 100.0) {
                alerts.add(SmartAlert.builder()
                        .id("GOAL_NEAR_COMPLETION")
                        .severity("INFO")
                        .title("Close to Savings Goal")
                        .description("Your current monthly surplus covers " + pct + "% of '" + goal.getGoalName() + "'.")
                        .amount(goal.getTargetAmount() - remaining)
                        .date(dateStr)
                        .recommendedAction("Stay on track this week to reach your milestone.")
                        .build());
            }
        }

        return alerts;
    }

    private List<ExpenseAnomaly> detectAnomalies(List<Expense> allExpenses, YearMonth currentMonth) {
        Map<String, List<Expense>> byCategory = allExpenses.stream()
                .filter(e -> e.getAmount() != null && e.getAmount() > 0 && e.getCategory() != null && e.getDate() != null)
                .collect(Collectors.groupingBy(
                        e -> e.getCategory().trim().toLowerCase(),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<ExpenseAnomaly> anomalies = new ArrayList<>();
        for (Map.Entry<String, List<Expense>> entry : byCategory.entrySet()) {
            List<Expense> catExpenses = entry.getValue();
            if (catExpenses.size() < 4) {
                continue; // Require at least 3 baseline transactions besides the candidate
            }

            for (Expense candidate : catExpenses) {
                if (!YearMonth.from(candidate.getDate()).equals(currentMonth)) {
                    continue;
                }
                List<Expense> baseline = catExpenses.stream()
                        .filter(e -> e != candidate)
                        .toList();
                double mean = baseline.stream().mapToDouble(Expense::getAmount).average().orElse(0.0);
                double variance = baseline.stream()
                        .mapToDouble(e -> Math.pow(e.getAmount() - mean, 2))
                        .average()
                        .orElse(0.0);
                double stdDev = Math.sqrt(variance);
                double threshold = Math.max(mean * 1.5, mean + 2.0 * stdDev);

                if (candidate.getAmount() > threshold && mean > 0) {
                    double ratio = Math.round((candidate.getAmount() / mean) * 10.0) / 10.0;
                    anomalies.add(ExpenseAnomaly.builder()
                            .expenseId(candidate.getId())
                            .category(candidate.getCategory())
                            .amount(candidate.getAmount())
                            .date(candidate.getDate().toString())
                            .categoryAverage(Math.round(mean * 100.0) / 100.0)
                            .reason("₹" + fmt(candidate.getAmount()) + " is " + ratio + "x higher than your ₹" + fmt(mean) + " average in " + candidate.getCategory() + ".")
                            .build());
                }
            }
        }
        return anomalies;
    }

    private Forecast buildForecast(
            double income, double currentSpent, List<Expense> allExpenses,
            Goal goal, YearMonth currentMonth, LocalDate today) {
        long currentMonthCount = allExpenses.stream()
                .filter(e -> e.getAmount() != null && e.getDate() != null && YearMonth.from(e.getDate()).equals(currentMonth))
                .count();

        if (currentMonthCount == 0 && income <= 0) {
            return Forecast.builder()
                    .sufficientData(false)
                    .methodology("Insufficient data: add monthly income and current month expenses to generate statistical estimates.")
                    .build();
        }

        int daysElapsed = Math.max(1, today.getDayOfMonth());
        int totalDays = currentMonth.lengthOfMonth();
        double dailyAvg = round2(currentSpent / daysElapsed);
        double estMonthEndSpend = round2(dailyAvg * totalDays);
        double estMonthEndBalance = round2(income - estMonthEndSpend);
        double projectedSavings = Math.max(0.0, estMonthEndBalance);

        String goalEstimate = "No active savings goal set";
        if (goal != null && goal.getTargetAmount() != null && goal.getTargetAmount() > 0) {
            if (projectedSavings <= 0) {
                goalEstimate = "Projected monthly surplus is ₹0; adjust spending to estimate completion";
            } else {
                double months = Math.ceil(goal.getTargetAmount() / projectedSavings);
                goalEstimate = "~" + (int) months + " month(s) at projected ₹" + fmt(projectedSavings) + "/month savings";
            }
        }

        return Forecast.builder()
                .sufficientData(true)
                .dailyAverageSpending(dailyAvg)
                .estimatedMonthEndSpending(estMonthEndSpend)
                .estimatedMonthEndBalance(estMonthEndBalance)
                .projectedMonthlySavings(projectedSavings)
                .goalCompletionEstimate(goalEstimate)
                .methodology("Statistical estimate based on current-month daily average (₹" + fmt(dailyAvg) + "/day × " + totalDays + " days).")
                .build();
    }

    private HealthScoreBreakdown computeHealthScore(double income, double currentSpent, Goal goal) {
        List<String> unavailable = new ArrayList<>();
        if (goal == null) {
            unavailable.add("Savings goal not configured");
        }
        if (income <= 0) {
            unavailable.add("Monthly income not set");
            return HealthScoreBreakdown.builder()
                    .limitedAssessment(true)
                    .totalScore(null)
                    .rating("Limited Assessment")
                    .formulaExplanation("Monthly income is required to compute savings rate (40 pts), budget adherence (40 pts), and expense buffer (20 pts).")
                    .unavailableInputs(unavailable)
                    .build();
        }

        double savingsRate = Math.max(0.0, (income - currentSpent) / income);
        int savingsPts = (int) Math.min(40, Math.round((savingsRate / 0.25) * 40));

        double spendRatio = currentSpent / income;
        int adherencePts;
        if (spendRatio <= 0.70) adherencePts = 40;
        else if (spendRatio <= 0.85) adherencePts = 28;
        else if (spendRatio <= 1.0) adherencePts = 14;
        else adherencePts = 0;

        int bufferPts = (currentSpent <= income) ? (int) Math.min(20, Math.round((1.0 - spendRatio) * 40)) : 0;
        int total = Math.min(100, Math.max(0, savingsPts + adherencePts + bufferPts));

        String rating = total >= 75 ? "Strong" : total >= 50 ? "Moderate" : "Needs Attention";

        return HealthScoreBreakdown.builder()
                .limitedAssessment(false)
                .totalScore(total)
                .rating(rating)
                .savingsRateScore(savingsPts)
                .budgetAdherenceScore(adherencePts)
                .bufferScore(bufferPts)
                .formulaExplanation("Score (0-100) = Savings Rate (up to 40 pts, 25%+ target) + Budget Adherence (up to 40 pts) + Income Buffer (up to 20 pts).")
                .unavailableInputs(unavailable)
                .build();
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private String fmt(double v) {
        return String.format("%,.0f", v);
    }
}
