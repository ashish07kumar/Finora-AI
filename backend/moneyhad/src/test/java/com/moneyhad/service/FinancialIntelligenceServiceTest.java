package com.moneyhad.service;

import com.moneyhad.dto.FinancialIntelligenceResponse;
import com.moneyhad.entity.Expense;
import com.moneyhad.entity.User;
import com.moneyhad.repository.ExpenseRepository;
import com.moneyhad.repository.GoalRepository;
import com.moneyhad.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FinancialIntelligenceServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private ExpenseRepository expenseRepository;
    @Mock private GoalRepository goalRepository;

    private FinancialIntelligenceService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new FinancialIntelligenceService(userRepository, expenseRepository, goalRepository);
        user = new User();
        user.setId(1L);
        user.setEmail("alice@example.com");
        user.setMonthlyIncome(50000.0);
    }

    @Test
    void detectsStatisticalOutlierAndGeneratesAlerts() {
        LocalDate today = LocalDate.now();
        Expense f1 = exp(1L, "Food", 500.0, today.minusMonths(2));
        Expense f2 = exp(2L, "Food", 600.0, today.minusMonths(1));
        Expense f3 = exp(3L, "Food", 550.0, today.withDayOfMonth(1));
        Expense outlier = exp(4L, "Food", 8500.0, today);
        Expense rent = exp(5L, "Rent", 36000.0, today);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(expenseRepository.findByUser(user)).thenReturn(List.of(f1, f2, f3, outlier, rent));
        when(goalRepository.findByUser(user)).thenReturn(Optional.empty());

        FinancialIntelligenceResponse res = service.analyze("alice@example.com");

        assertFalse(res.getAlerts().isEmpty());
        assertEquals(1, res.getAnomalies().size());
        assertEquals(8500.0, res.getAnomalies().get(0).getAmount());
        assertTrue(res.getForecast().isSufficientData());
        assertFalse(res.getHealthScore().isLimitedAssessment());
    }

    @Test
    void zeroIncome_returnsLimitedHealthAssessment() {
        user.setMonthlyIncome(0.0);
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(expenseRepository.findByUser(user)).thenReturn(List.of());
        when(goalRepository.findByUser(user)).thenReturn(Optional.empty());

        FinancialIntelligenceResponse res = service.analyze("alice@example.com");

        assertTrue(res.getHealthScore().isLimitedAssessment());
        assertNull(res.getHealthScore().getTotalScore());
    }

    private Expense exp(Long id, String cat, Double amt, LocalDate date) {
        Expense e = new Expense();
        e.setId(id);
        e.setUser(user);
        e.setCategory(cat);
        e.setAmount(amt);
        e.setDate(date);
        return e;
    }
}
