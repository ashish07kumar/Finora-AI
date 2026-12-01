package com.moneyhad.service;

import com.moneyhad.dto.ExpenseRequest;
import com.moneyhad.entity.Expense;
import com.moneyhad.entity.User;
import com.moneyhad.repository.ExpenseRepository;
import com.moneyhad.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock private ExpenseRepository expenseRepository;
    @Mock private UserRepository userRepository;
    @Mock private AiInsightsService aiInsightsService;

    private ExpenseService expenseService;
    private User alice;
    private Expense aliceExpense;

    @BeforeEach
    void setUp() {
        expenseService = new ExpenseService(expenseRepository, userRepository, aiInsightsService);
        alice = new User();
        alice.setId(1L);
        alice.setEmail("alice@example.com");

        aliceExpense = new Expense();
        aliceExpense.setId(10L);
        aliceExpense.setUser(alice);
        aliceExpense.setCategory("Food");
        aliceExpense.setAmount(500.0);
    }

    @Test
    void deleteExpense_rejectsDifferentUser() {
        when(expenseRepository.findById(10L)).thenReturn(Optional.of(aliceExpense));

        assertThrows(SecurityException.class,
                () -> expenseService.deleteExpense(10L, "bob@example.com"));
        verify(expenseRepository, never()).deleteById(any());
    }

    @Test
    void updateExpense_rejectsDifferentUser() {
        when(expenseRepository.findById(10L)).thenReturn(Optional.of(aliceExpense));
        ExpenseRequest req = new ExpenseRequest();
        req.setCategory("Food");
        req.setAmount(999.0);

        assertThrows(SecurityException.class,
                () -> expenseService.updateExpense(10L, req, "bob@example.com"));
        verify(expenseRepository, never()).save(any());
    }

    @Test
    void addExpense_evictsAiCacheAndSaves() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        ExpenseRequest req = new ExpenseRequest();
        req.setCategory("Food");
        req.setAmount(250.0);
        req.setDescription("Lunch");

        String msg = expenseService.addExpense(req, "alice@example.com");

        assertEquals("Expense Added Successfully", msg);
        verify(expenseRepository).save(any(Expense.class));
        verify(aiInsightsService).evictCache("alice@example.com");
    }
}
