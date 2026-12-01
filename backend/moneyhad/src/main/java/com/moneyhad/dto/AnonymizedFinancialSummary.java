package com.moneyhad.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

/**
 * Anonymized financial summary sent to the external AI service.
 * Intentionally excludes all PII (names, emails, passwords, OTPs, tokens, IDs).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnonymizedFinancialSummary {

    private String currency;
    private int currentMonth;
    private int currentYear;

    private double monthlyIncome;
    private double currentMonthExpenses;
    private double remainingBalance;
    private double previousMonthExpenses;
    private Double spendingTrendPercent;
    private String spendingTrendDirection;

    private double dailyAverageSpending;
    private double last7DaysSpending;
    private Double budgetUtilizationPercent;
    private Double savingsRatePercent;

    private Map<String, Double> categoryWiseExpenses;
    private String largestSpendingCategory;
    private double largestCategoryAmount;
    private List<String> recurringCategories;

    private Double needsBudget;
    private Double wantsBudget;
    private Double savingsTarget;

    private String savingsGoalName;
    private Double savingsGoalTarget;
    private Double currentSavings;
    private Double savingsProgressPercent;

    private String riskPreference;
    private int currentMonthExpenseCount;
}
