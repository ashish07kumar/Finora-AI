package com.moneyhad.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialIntelligenceResponse {

    private List<SmartAlert> alerts;
    private List<ExpenseAnomaly> anomalies;
    private Forecast forecast;
    private HealthScoreBreakdown healthScore;

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SmartAlert {
        private String id;
        private String severity; // HIGH, MEDIUM, INFO
        private String title;
        private String description;
        private Double amount;
        private String date;
        private String recommendedAction;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ExpenseAnomaly {
        private Long expenseId;
        private String category;
        private Double amount;
        private String date;
        private Double categoryAverage;
        private String reason;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Forecast {
        private boolean sufficientData;
        private double dailyAverageSpending;
        private double estimatedMonthEndSpending;
        private double estimatedMonthEndBalance;
        private double projectedMonthlySavings;
        private String goalCompletionEstimate;
        private String methodology;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class HealthScoreBreakdown {
        private boolean limitedAssessment;
        private Integer totalScore;
        private String rating;
        private Integer savingsRateScore;
        private Integer budgetAdherenceScore;
        private Integer bufferScore;
        private String formulaExplanation;
        private List<String> unavailableInputs;
    }
}
