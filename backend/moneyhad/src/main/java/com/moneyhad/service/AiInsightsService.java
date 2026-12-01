package com.moneyhad.service;

import com.moneyhad.dto.AiInsightsResponse;
import com.moneyhad.dto.AnonymizedFinancialSummary;
import com.moneyhad.entity.Budget;
import com.moneyhad.entity.Expense;
import com.moneyhad.entity.Goal;
import com.moneyhad.entity.User;
import com.moneyhad.repository.BudgetRepository;
import com.moneyhad.repository.ExpenseRepository;
import com.moneyhad.repository.GoalRepository;
import com.moneyhad.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestrates financial data aggregation (in Java using BigDecimal),
 * anonymization,
 * per-user caching, rate limiting, Gemini AI invocation, and explicit fallback.
 */
@Service
public class AiInsightsService {

    private static final Logger log = LoggerFactory.getLogger(AiInsightsService.class);
    private static final Duration CACHE_TTL = Duration.ofMinutes(15);
    private static final Duration REFRESH_COOLDOWN = Duration.ofSeconds(10);

    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final BudgetRepository budgetRepository;
    private final GoalRepository goalRepository;
    private final GeminiService geminiService;

    private final ConcurrentHashMap<String, CachedInsight> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> lastRefreshRequest = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Object> userLocks = new ConcurrentHashMap<>();

    public AiInsightsService(
            UserRepository userRepository,
            ExpenseRepository expenseRepository,
            BudgetRepository budgetRepository,
            GoalRepository goalRepository,
            GeminiService geminiService) {
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
        this.budgetRepository = budgetRepository;
        this.goalRepository = goalRepository;
        this.geminiService = geminiService;
    }

    public AiInsightsResponse getInsightsForUser(String email, boolean refresh, boolean consent) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return AiInsightsResponse.builder()
                    .summary("User account not found.")
                    .spendingObservations(Collections.emptyList())
                    .budgetAnalysis(Collections.emptyList())
                    .savingsRecommendations(Collections.emptyList())
                    .budgetingTips(Collections.emptyList())
                    .riskObservations(Collections.emptyList())
                    .goalAnalysis(Collections.emptyList())
                    .unusualExpenses(Collections.emptyList())
                    .actionPlan(Collections.emptyList())
                    .source("RULE_BASED_FALLBACK")
                    .aiGenerated(false)
                    .cached(false)
                    .generatedAt(Instant.now().toString())
                    .notice("Unable to load user profile.")
                    .build();
        }

        AnonymizedFinancialSummary summary = buildAnonymizedSummary(user, YearMonth.now());

        if (!consent) {
            return AiInsightsResponse.builder()
                    .summary(
                            "Enable AI Financial Insights to get personalized budgeting recommendations powered by Google Gemini.")
                    .spendingObservations(Collections.emptyList())
                    .budgetAnalysis(Collections.emptyList())
                    .savingsRecommendations(Collections.emptyList())
                    .budgetingTips(Collections.emptyList())
                    .riskObservations(Collections.emptyList())
                    .goalAnalysis(Collections.emptyList())
                    .unusualExpenses(Collections.emptyList())
                    .actionPlan(Collections.emptyList())
                    .source("CONSENT_REQUIRED")
                    .aiGenerated(false)
                    .cached(false)
                    .generatedAt(Instant.now().toString())
                    .notice("User consent is required before sending anonymized financial data to Google Gemini AI.")
                    .largestCategory(summary.getLargestSpendingCategory())
                    .currentMonthSpent(summary.getCurrentMonthExpenses())
                    .previousMonthSpent(summary.getPreviousMonthExpenses())
                    .spendingTrendPercent(summary.getSpendingTrendPercent())
                    .savingsRatePercent(summary.getSavingsRatePercent())
                    .budgetUtilizationPercent(summary.getBudgetUtilizationPercent())
                    .build();
        }

        String fingerprint = computeFingerprint(summary);
        Object lock = userLocks.computeIfAbsent(email, k -> new Object());

        synchronized (lock) {
            CachedInsight existing = cache.get(email);
            Instant now = Instant.now();

            if (!refresh && existing != null && existing.isValid(fingerprint, now, CACHE_TTL)) {
                return copyAsCached(existing.response);
            }

            if (refresh && existing != null) {
                Instant lastManual = lastRefreshRequest.get(email);
                if (lastManual != null && Duration.between(lastManual, now).compareTo(REFRESH_COOLDOWN) < 0) {
                    AiInsightsResponse rateLimited = copyAsCached(existing.response);
                    rateLimited
                            .setNotice("Showing recent insights. Please wait a few seconds before refreshing again.");
                    return rateLimited;
                }
            }

            if (refresh) {
                lastRefreshRequest.put(email, now);
            }

            GeminiService.GeminiResult aiResult = geminiService.generateFinancialInsights(summary);

            if (aiResult.isAvailable()) {
                AiInsightsResponse response = AiInsightsResponse.builder()
                        .summary(aiResult.getSummary())
                        .spendingObservations(aiResult.getSpendingObservations())
                        .budgetAnalysis(aiResult.getBudgetAnalysis())
                        .savingsRecommendations(aiResult.getSavingsRecommendations())
                        .budgetingTips(aiResult.getBudgetingTips())
                        .riskObservations(aiResult.getRiskObservations())
                        .goalAnalysis(aiResult.getGoalAnalysis())
                        .unusualExpenses(aiResult.getUnusualExpenses())
                        .actionPlan(aiResult.getActionPlan())
                        .source("GEMINI_AI")
                        .aiGenerated(true)
                        .cached(false)
                        .generatedAt(now.toString())
                        .model(aiResult.getModel())
                        .notice(null)
                        .largestCategory(summary.getLargestSpendingCategory())
                        .currentMonthSpent(summary.getCurrentMonthExpenses())
                        .previousMonthSpent(summary.getPreviousMonthExpenses())
                        .spendingTrendPercent(summary.getSpendingTrendPercent())
                        .savingsRatePercent(summary.getSavingsRatePercent())
                        .budgetUtilizationPercent(summary.getBudgetUtilizationPercent())
                        .build();

                cache.put(email, new CachedInsight(fingerprint, now, response));
                return response;
            }

            return buildRuleBasedFallback(summary, aiResult.getErrorReason(), now);
        }
    }

    public void evictCache(String email) {
        if (email != null) {
            cache.remove(email);
        }
    }

    /**
     * Performs all financial arithmetic in Java using BigDecimal and produces
     * a strictly anonymized summary with zero PII.
     */
    public AnonymizedFinancialSummary buildAnonymizedSummary(User user, YearMonth currentMonth) {
        YearMonth previousMonth = currentMonth.minusMonths(1);
        LocalDate today = LocalDate.now();
        LocalDate sevenDaysAgo = today.minusDays(6);

        BigDecimal incomeBd = user.getMonthlyIncome() != null && user.getMonthlyIncome() > 0
                ? BigDecimal.valueOf(user.getMonthlyIncome())
                : BigDecimal.ZERO;

        List<Expense> allExpenses = expenseRepository.findByUser(user);
        if (allExpenses == null) {
            allExpenses = Collections.emptyList();
        }

        BigDecimal currentMonthTotal = BigDecimal.ZERO;
        BigDecimal previousMonthTotal = BigDecimal.ZERO;
        BigDecimal last7DaysTotal = BigDecimal.ZERO;
        int currentMonthCount = 0;
        Map<String, BigDecimal> categoryTotalsBd = new LinkedHashMap<>();
        Map<String, Set<YearMonth>> categoryMonths = new HashMap<>();

        for (Expense expense : allExpenses) {
            if (expense == null || expense.getAmount() == null || expense.getAmount() <= 0
                    || expense.getDate() == null) {
                continue;
            }
            BigDecimal amt = BigDecimal.valueOf(expense.getAmount());
            LocalDate date = expense.getDate();
            YearMonth expenseMonth = YearMonth.from(date);
            String category = normalizeCategory(expense.getCategory());
            categoryMonths.computeIfAbsent(category, k -> new HashSet<>()).add(expenseMonth);

            if (expenseMonth.equals(currentMonth)) {
                currentMonthTotal = currentMonthTotal.add(amt);
                currentMonthCount++;
                categoryTotalsBd.merge(category, amt, BigDecimal::add);
            } else if (expenseMonth.equals(previousMonth)) {
                previousMonthTotal = previousMonthTotal.add(amt);
            }

            if (!date.isBefore(sevenDaysAgo) && !date.isAfter(today)) {
                last7DaysTotal = last7DaysTotal.add(amt);
            }
        }

        Map<String, Double> categoryTotals = new LinkedHashMap<>();
        String largestCategory = null;
        BigDecimal largestAmount = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> entry : categoryTotalsBd.entrySet()) {
            BigDecimal rounded = entry.getValue().setScale(2, RoundingMode.HALF_UP);
            categoryTotals.put(entry.getKey(), rounded.doubleValue());
            if (entry.getValue().compareTo(largestAmount) > 0) {
                largestAmount = entry.getValue();
                largestCategory = entry.getKey();
            }
        }

        List<String> recurringCategories = categoryMonths.entrySet().stream()
                .filter(e -> e.getValue().size() >= 2)
                .map(Map.Entry::getKey)
                .sorted()
                .toList();

        BigDecimal remainingBalance = incomeBd.subtract(currentMonthTotal);
        int daysElapsed = Math.max(1, today.getMonthValue() == currentMonth.getMonthValue()
                && today.getYear() == currentMonth.getYear()
                        ? today.getDayOfMonth()
                        : currentMonth.lengthOfMonth());
        BigDecimal dailyAvg = currentMonthTotal.divide(BigDecimal.valueOf(daysElapsed), 2, RoundingMode.HALF_UP);

        Double trendPercent = null;
        String trendDirection = "NO_PRIOR_DATA";
        if (previousMonthTotal.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal diff = currentMonthTotal.subtract(previousMonthTotal);
            trendPercent = diff.multiply(BigDecimal.valueOf(100))
                    .divide(previousMonthTotal, 1, RoundingMode.HALF_UP)
                    .doubleValue();
            if (trendPercent > 5.0) {
                trendDirection = "INCREASED";
            } else if (trendPercent < -5.0) {
                trendDirection = "DECREASED";
            } else {
                trendDirection = "STABLE";
            }
        }

        Double budgetUtilization = null;
        Double savingsRate = null;
        if (incomeBd.compareTo(BigDecimal.ZERO) > 0) {
            budgetUtilization = currentMonthTotal.multiply(BigDecimal.valueOf(100))
                    .divide(incomeBd, 1, RoundingMode.HALF_UP)
                    .doubleValue();
            savingsRate = remainingBalance.multiply(BigDecimal.valueOf(100))
                    .divide(incomeBd, 1, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        Budget budget = null;
        try {
            budget = budgetRepository.findFirstByEmailOrderByIdDesc(user.getEmail()).orElse(null);
        } catch (DataAccessException ex) {
            log.warn("Could not load persisted budget record ({}); using 50-30-20 income ratios.",
                    ex.getClass().getSimpleName());
        }

        Double needsBudget = budget != null && budget.getNeedsBudget() != null
                ? budget.getNeedsBudget()
                : (incomeBd.compareTo(BigDecimal.ZERO) > 0
                        ? incomeBd.multiply(BigDecimal.valueOf(0.50)).setScale(2, RoundingMode.HALF_UP).doubleValue()
                        : null);
        Double wantsBudget = budget != null && budget.getWantsBudget() != null
                ? budget.getWantsBudget()
                : (incomeBd.compareTo(BigDecimal.ZERO) > 0
                        ? incomeBd.multiply(BigDecimal.valueOf(0.30)).setScale(2, RoundingMode.HALF_UP).doubleValue()
                        : null);
        Double savingsTarget = budget != null && budget.getSavingsTarget() != null
                ? budget.getSavingsTarget()
                : (incomeBd.compareTo(BigDecimal.ZERO) > 0
                        ? incomeBd.multiply(BigDecimal.valueOf(0.20)).setScale(2, RoundingMode.HALF_UP).doubleValue()
                        : null);

        Goal goal = goalRepository.findByUser(user).orElse(null);
        String goalName = goal != null ? goal.getGoalName() : null;
        Double goalTarget = goal != null ? goal.getTargetAmount() : null;
        double currentSavings = incomeBd.compareTo(BigDecimal.ZERO) > 0
                ? Math.max(0.0, remainingBalance.setScale(2, RoundingMode.HALF_UP).doubleValue())
                : 0.0;
        Double savingsProgressPercent = null;
        if (goalTarget != null && goalTarget > 0.0) {
            savingsProgressPercent = BigDecimal.valueOf(currentSavings)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(goalTarget), 1, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        return AnonymizedFinancialSummary.builder()
                .currency("INR")
                .currentMonth(currentMonth.getMonthValue())
                .currentYear(currentMonth.getYear())
                .monthlyIncome(incomeBd.setScale(2, RoundingMode.HALF_UP).doubleValue())
                .currentMonthExpenses(currentMonthTotal.setScale(2, RoundingMode.HALF_UP).doubleValue())
                .remainingBalance(remainingBalance.setScale(2, RoundingMode.HALF_UP).doubleValue())
                .previousMonthExpenses(previousMonthTotal.setScale(2, RoundingMode.HALF_UP).doubleValue())
                .spendingTrendPercent(trendPercent)
                .spendingTrendDirection(trendDirection)
                .dailyAverageSpending(dailyAvg.doubleValue())
                .last7DaysSpending(last7DaysTotal.setScale(2, RoundingMode.HALF_UP).doubleValue())
                .budgetUtilizationPercent(budgetUtilization)
                .savingsRatePercent(savingsRate)
                .categoryWiseExpenses(categoryTotals)
                .largestSpendingCategory(largestCategory)
                .largestCategoryAmount(largestAmount.setScale(2, RoundingMode.HALF_UP).doubleValue())
                .recurringCategories(recurringCategories)
                .needsBudget(needsBudget)
                .wantsBudget(wantsBudget)
                .savingsTarget(savingsTarget)
                .savingsGoalName(goalName)
                .savingsGoalTarget(goalTarget != null ? round2(goalTarget) : null)
                .currentSavings(currentSavings)
                .savingsProgressPercent(savingsProgressPercent)
                .riskPreference(user.getRiskAppetite())
                .currentMonthExpenseCount(currentMonthCount)
                .build();
    }

    private AiInsightsResponse buildRuleBasedFallback(
            AnonymizedFinancialSummary summary,
            String reason,
            Instant now) {

        double income = summary.getMonthlyIncome();
        double spent = summary.getCurrentMonthExpenses();
        String topCat = summary.getLargestSpendingCategory();

        List<String> observations = new ArrayList<>();
        List<String> budgetAnalysis = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();
        List<String> tips = new ArrayList<>();
        List<String> risks = new ArrayList<>();
        List<String> goals = new ArrayList<>();
        List<String> actionPlan = new ArrayList<>();

        String text;
        if (income <= 0) {
            text = "Monthly income is not set (₹0). Add your monthly income in your profile to unlock accurate budget ratio insights.";
            observations.add("Current month expenses recorded: ₹" + formatInr(spent) + ".");
            recommendations.add("Update your monthly income to establish a 50-30-20 savings baseline.");
            tips.add("Log all daily expenses consistently to identify spending patterns.");
            actionPlan.add("Open Profile or Settings and enter your monthly income.");
        } else if (spent <= 0) {
            text = "No expenses recorded for this month yet against your ₹" + formatInr(income) + " monthly income.";
            observations
                    .add("Remaining balance is ₹" + formatInr(summary.getRemainingBalance()) + " (100% available).");
            recommendations
                    .add("Aim to set aside ₹" + formatInr(income * 0.20) + " (20%) into savings early in the month.");
            tips.add("Categorize upcoming expenses under Food, Rent, Transport, and Utilities for clearer tracking.");
            actionPlan.add("Log your first expense for this month to begin tracking utilization.");
        } else if (spent > income * 0.80) {
            double pct = Math.round((spent / income) * 100.0);
            text = "High spending alert: You have spent " + pct + "% (₹" + formatInr(spent) + ") of your ₹"
                    + formatInr(income) + " monthly income.";
            observations.add("Remaining balance is ₹" + formatInr(summary.getRemainingBalance()) + ".");
            budgetAnalysis.add("Budget utilization is at " + pct + "%, exceeding the 80% caution threshold.");
            risks.add("High risk of overspending before month-end if daily pace (₹"
                    + formatInr(summary.getDailyAverageSpending()) + "/day) continues.");
            if (topCat != null) {
                observations.add("Largest expense category this month is " + topCat + " (₹"
                        + formatInr(summary.getLargestCategoryAmount()) + ").");
                tips.add("Review " + topCat + " expenses first to find quick reductions.");
            }
            recommendations.add("Pause non-essential discretionary spending for the rest of the month.");
            actionPlan.add("Set a strict daily spend cap for the remaining days of the month.");
        } else if (spent > income * 0.50) {
            double pct = Math.round((spent / income) * 100.0);
            text = "Moderate spending: You have used " + pct + "% (₹" + formatInr(spent) + ") of your ₹"
                    + formatInr(income) + " monthly income.";
            budgetAnalysis.add("Budget utilization is " + pct + "%, leaving " + (100 - pct)
                    + "% for remaining needs and savings.");
            if (topCat != null) {
                observations.add("Top spending category is " + topCat + " at ₹"
                        + formatInr(summary.getLargestCategoryAmount()) + ".");
                tips.add("Monitor " + topCat + " spending to stay comfortably within your 30% wants allocation.");
            }
            recommendations.add("Consider transferring ₹" + formatInr(Math.max(0, summary.getRemainingBalance() * 0.25))
                    + " toward your savings goal.");
            actionPlan.add("Review weekly discretionary spending before the weekend.");
        } else {
            double pct = Math.round((spent / income) * 100.0);
            text = "Healthy budget control: You have spent " + pct + "% (₹" + formatInr(spent) + ") of your ₹"
                    + formatInr(income) + " monthly income.";
            observations.add("You still have ₹" + formatInr(summary.getRemainingBalance()) + " remaining this month.");
            budgetAnalysis.add("Well within the 50-30-20 guideline with a "
                    + (summary.getSavingsRatePercent() != null ? summary.getSavingsRatePercent() + "%" : "healthy")
                    + " savings rate.");
            recommendations.add("Maintain your current pace and allocate surplus funds toward your savings target.");
            if (topCat != null) {
                tips.add("Your largest category so far is " + topCat + " (₹"
                        + formatInr(summary.getLargestCategoryAmount()) + ").");
            }
            actionPlan.add("Transfer planned monthly savings into a dedicated savings account.");
        }

        if (summary.getSavingsGoalName() != null && summary.getSavingsProgressPercent() != null) {
            goals.add("Goal '" + summary.getSavingsGoalName() + "' is at " + summary.getSavingsProgressPercent()
                    + "% of ₹" + formatInr(summary.getSavingsGoalTarget()) + ".");
        }

        String fallbackNotice = (reason != null && !reason.isBlank())
                ? reason + " Showing rule-based guidance (not AI-generated)."
                : "Gemini AI is currently unavailable. Showing rule-based guidance (not AI-generated).";

        return AiInsightsResponse.builder()
                .summary(text)
                .spendingObservations(observations)
                .budgetAnalysis(budgetAnalysis)
                .savingsRecommendations(recommendations)
                .budgetingTips(tips)
                .riskObservations(risks)
                .goalAnalysis(goals)
                .unusualExpenses(Collections.emptyList())
                .actionPlan(actionPlan)
                .source("RULE_BASED_FALLBACK")
                .aiGenerated(false)
                .cached(false)
                .generatedAt(now.toString())
                .model(null)
                .notice(fallbackNotice)
                .largestCategory(summary.getLargestSpendingCategory())
                .currentMonthSpent(summary.getCurrentMonthExpenses())
                .previousMonthSpent(summary.getPreviousMonthExpenses())
                .spendingTrendPercent(summary.getSpendingTrendPercent())
                .savingsRatePercent(summary.getSavingsRatePercent())
                .budgetUtilizationPercent(summary.getBudgetUtilizationPercent())
                .build();
    }

    private AiInsightsResponse copyAsCached(AiInsightsResponse src) {
        return AiInsightsResponse.builder()
                .summary(src.getSummary())
                .spendingObservations(src.getSpendingObservations())
                .budgetAnalysis(src.getBudgetAnalysis())
                .savingsRecommendations(src.getSavingsRecommendations())
                .budgetingTips(src.getBudgetingTips())
                .riskObservations(src.getRiskObservations())
                .goalAnalysis(src.getGoalAnalysis())
                .unusualExpenses(src.getUnusualExpenses())
                .actionPlan(src.getActionPlan())
                .source(src.getSource())
                .aiGenerated(src.isAiGenerated())
                .cached(true)
                .generatedAt(src.getGeneratedAt())
                .model(src.getModel())
                .notice(src.getNotice())
                .largestCategory(src.getLargestCategory())
                .currentMonthSpent(src.getCurrentMonthSpent())
                .previousMonthSpent(src.getPreviousMonthSpent())
                .spendingTrendPercent(src.getSpendingTrendPercent())
                .savingsRatePercent(src.getSavingsRatePercent())
                .budgetUtilizationPercent(src.getBudgetUtilizationPercent())
                .build();
    }

    private String computeFingerprint(AnonymizedFinancialSummary s) {
        return Objects.hash(
                s.getCurrentYear(),
                s.getCurrentMonth(),
                s.getMonthlyIncome(),
                s.getCurrentMonthExpenses(),
                s.getPreviousMonthExpenses(),
                s.getCategoryWiseExpenses(),
                s.getSavingsGoalName(),
                s.getSavingsGoalTarget(),
                s.getNeedsBudget(),
                s.getWantsBudget(),
                s.getSavingsTarget(),
                s.getRiskPreference()) + "";
    }

    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return "Uncategorized";
        }
        String trimmed = category.trim();
        return trimmed.substring(0, 1).toUpperCase() + trimmed.substring(1).toLowerCase();
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private String formatInr(double value) {
        return String.format("%,.0f", value);
    }

    private static class CachedInsight {
        private final String fingerprint;
        private final Instant createdAt;
        private final AiInsightsResponse response;

        private CachedInsight(String fingerprint, Instant createdAt, AiInsightsResponse response) {
            this.fingerprint = fingerprint;
            this.createdAt = createdAt;
            this.response = response;
        }

        private boolean isValid(String currentFingerprint, Instant now, Duration ttl) {
            return Objects.equals(fingerprint, currentFingerprint)
                    && Duration.between(createdAt, now).compareTo(ttl) < 0;
        }
    }
}
