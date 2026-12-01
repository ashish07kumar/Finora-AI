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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiInsightsServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private ExpenseRepository expenseRepository;
    @Mock private BudgetRepository budgetRepository;
    @Mock private GoalRepository goalRepository;
    @Mock private GeminiService geminiService;

    private AiInsightsService aiInsightsService;
    private User user;

    @BeforeEach
    void setUp() {
        aiInsightsService = new AiInsightsService(
                userRepository, expenseRepository, budgetRepository, goalRepository, geminiService
        );
        user = new User();
        user.setId(1L);
        user.setName("Rishu Kumar");
        user.setEmail("rishu@example.com");
        user.setPassword("secret-hash");
        user.setOtp("123456");
        user.setMonthlyIncome(60000.0);
        user.setRiskAppetite("Moderate");
        user.setFinancialGoal("Emergency Fund");
        user.setVerified(true);
    }

    @Test
    void filtersExpensesByCurrentAndPreviousMonthAndAnonymizesPii() {
        YearMonth now = YearMonth.now();
        LocalDate thisMonth1 = now.atDay(5);
        LocalDate thisMonth2 = now.atDay(10);
        LocalDate lastMonth = now.minusMonths(1).atDay(15);
        LocalDate twoMonthsAgo = now.minusMonths(2).atDay(10);

        Expense e1 = expense("food", 5000.0, thisMonth1);
        Expense e2 = expense("RENT", 20000.0, thisMonth2);
        Expense e3 = expense("Travel", 10000.0, lastMonth);
        Expense e4 = expense("Old", 99999.0, twoMonthsAgo);

        when(userRepository.findByEmail("rishu@example.com")).thenReturn(Optional.of(user));
        when(expenseRepository.findByUser(user)).thenReturn(List.of(e1, e2, e3, e4));
        when(budgetRepository.findFirstByEmailOrderByIdDesc("rishu@example.com")).thenReturn(Optional.of(new Budget()));
        Goal goal = new Goal();
        goal.setGoalName("Emergency Fund");
        goal.setTargetAmount(100000.0);
        when(goalRepository.findByUser(user)).thenReturn(Optional.of(goal));
        when(geminiService.generateFinancialInsights(any())).thenReturn(
                GeminiService.GeminiResult.success(
                        "You spent ₹25,000 this month.",
                        List.of("Rent is largest."),
                        List.of("Save ₹12,000."),
                        List.of("Cap food at ₹4,500."),
                        "gemini-2.5-flash"
                )
        );

        AiInsightsResponse response = aiInsightsService.getInsightsForUser("rishu@example.com", false, true);

        ArgumentCaptor<AnonymizedFinancialSummary> captor = ArgumentCaptor.forClass(AnonymizedFinancialSummary.class);
        verify(geminiService).generateFinancialInsights(captor.capture());

        AnonymizedFinancialSummary sent = captor.getValue();
        assertEquals(25000.0, sent.getCurrentMonthExpenses());
        assertEquals(10000.0, sent.getPreviousMonthExpenses());
        assertEquals(35000.0, sent.getRemainingBalance());
        assertEquals("Rent", sent.getLargestSpendingCategory());
        assertEquals(2, sent.getCategoryWiseExpenses().size());
        assertEquals("INCREASED", sent.getSpendingTrendDirection());

        assertTrue(response.isAiGenerated());
        assertEquals("GEMINI_AI", response.getSource());
        assertEquals(25000.0, response.getCurrentMonthSpent());
    }

    @Test
    void consentRequired_doesNotCallGemini() {
        when(userRepository.findByEmail("rishu@example.com")).thenReturn(Optional.of(user));
        when(expenseRepository.findByUser(user)).thenReturn(List.of());
        when(budgetRepository.findFirstByEmailOrderByIdDesc("rishu@example.com")).thenReturn(Optional.empty());
        when(goalRepository.findByUser(user)).thenReturn(Optional.empty());

        AiInsightsResponse response = aiInsightsService.getInsightsForUser("rishu@example.com", false, false);

        assertEquals("CONSENT_REQUIRED", response.getSource());
        assertFalse(response.isAiGenerated());
        verifyNoInteractions(geminiService);
    }

    @Test
    void userWithNoExpensesAndZeroIncome_fallsBackCleanlyWhenGeminiUnavailable() {
        user.setMonthlyIncome(0.0);
        when(userRepository.findByEmail("rishu@example.com")).thenReturn(Optional.of(user));
        when(expenseRepository.findByUser(user)).thenReturn(List.of());
        when(budgetRepository.findFirstByEmailOrderByIdDesc("rishu@example.com")).thenReturn(Optional.empty());
        when(goalRepository.findByUser(user)).thenReturn(Optional.empty());
        when(geminiService.generateFinancialInsights(any()))
                .thenReturn(GeminiService.GeminiResult.unavailable("Gemini API key is not configured."));

        AiInsightsResponse response = aiInsightsService.getInsightsForUser("rishu@example.com", false, true);

        assertEquals("RULE_BASED_FALLBACK", response.getSource());
        assertFalse(response.isAiGenerated());
        assertTrue(response.getSummary().contains("Monthly income is not set"));
        assertTrue(response.getNotice().contains("not AI-generated"));
    }

    @Test
    void cachesResultAndAvoidsDuplicateGeminiCalls() {
        when(userRepository.findByEmail("rishu@example.com")).thenReturn(Optional.of(user));
        when(expenseRepository.findByUser(user)).thenReturn(List.of());
        when(budgetRepository.findFirstByEmailOrderByIdDesc("rishu@example.com")).thenReturn(Optional.empty());
        when(goalRepository.findByUser(user)).thenReturn(Optional.empty());
        when(geminiService.generateFinancialInsights(any())).thenReturn(
                GeminiService.GeminiResult.success("Cached summary", List.of(), List.of(), List.of(), "gemini-2.5-flash")
        );

        AiInsightsResponse first = aiInsightsService.getInsightsForUser("rishu@example.com", false, true);
        AiInsightsResponse second = aiInsightsService.getInsightsForUser("rishu@example.com", false, true);

        assertFalse(first.isCached());
        assertTrue(second.isCached());
        verify(geminiService, times(1)).generateFinancialInsights(any());
    }

    private Expense expense(String category, Double amount, LocalDate date) {
        Expense e = new Expense();
        e.setUser(user);
        e.setCategory(category);
        e.setAmount(amount);
        e.setDate(date);
        return e;
    }
}
