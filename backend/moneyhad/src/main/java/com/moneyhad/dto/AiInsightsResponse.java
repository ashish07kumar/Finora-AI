package com.moneyhad.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Structured AI financial insights response returned by GET /api/dashboard/insights.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiInsightsResponse {

    private String summary;
    private List<String> spendingObservations;
    private List<String> budgetAnalysis;
    private List<String> savingsRecommendations;
    private List<String> budgetingTips;
    private List<String> riskObservations;
    private List<String> goalAnalysis;
    private List<String> unusualExpenses;
    private List<String> actionPlan;

    /**
     * "GEMINI_AI", "RULE_BASED_FALLBACK", or "CONSENT_REQUIRED"
     */
    private String source;
    private boolean aiGenerated;
    private boolean cached;
    private String generatedAt;
    private String model;
    private String notice;

    private String largestCategory;
    private double currentMonthSpent;
    private double previousMonthSpent;
    private Double spendingTrendPercent;
    private Double savingsRatePercent;
    private Double budgetUtilizationPercent;
}
