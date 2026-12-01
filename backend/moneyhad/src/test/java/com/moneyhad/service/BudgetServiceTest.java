package com.moneyhad.service;

import com.moneyhad.dto.BudgetPlanResponse;
import com.moneyhad.entity.Budget;
import com.moneyhad.entity.User;
import com.moneyhad.repository.BudgetRepository;
import com.moneyhad.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private BudgetRepository budgetRepository;

    private BudgetService budgetService;
    private User user;

    @BeforeEach
    void setUp() {
        budgetService = new BudgetService(userRepository, budgetRepository);
        user = new User();
        user.setId(1L);
        user.setEmail("alice@example.com");
        user.setMonthlyIncome(100000.0);
    }

    @Test
    void repeatedDashboardLoading_getBudgetPlanNeverWritesToDb() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(budgetRepository.findFirstByEmailOrderByIdDesc("alice@example.com")).thenReturn(Optional.empty());

        for (int i = 0; i < 10; i++) {
            BudgetPlanResponse plan = budgetService.getBudgetPlan("alice@example.com");
            assertEquals(50000.0, plan.getNeedsBudget());
            assertEquals(30000.0, plan.getWantsBudget());
            assertEquals(20000.0, plan.getSavingsTarget());
        }

        verify(budgetRepository, never()).save(any());
    }

    @Test
    void generateBudget_isIdempotentWhenMatchingBudgetExists() {
        Budget existing = new Budget();
        existing.setId(26L);
        existing.setEmail("alice@example.com");
        existing.setNeedsBudget(50000.0);
        existing.setWantsBudget(30000.0);
        existing.setSavingsTarget(20000.0);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(budgetRepository.findFirstByEmailOrderByIdDesc("alice@example.com")).thenReturn(Optional.of(existing));

        BudgetPlanResponse res = budgetService.generateBudget("alice@example.com");

        assertEquals(50000.0, res.getNeedsBudget());
        verify(budgetRepository, never()).save(any());
    }

    @Test
    void upsertBudget_updatesExistingRowInsteadOfCreatingNewOne() {
        Budget existing = new Budget();
        existing.setId(42L);
        existing.setEmail("alice@example.com");
        existing.setNeedsBudget(25000.0);
        existing.setWantsBudget(15000.0);
        existing.setSavingsTarget(10000.0);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(budgetRepository.findFirstByEmailOrderByIdDesc("alice@example.com")).thenReturn(Optional.of(existing));
        when(budgetRepository.save(any(Budget.class))).thenAnswer(inv -> inv.getArgument(0));

        BudgetPlanResponse res = budgetService.upsertBudget("alice@example.com");

        assertEquals(50000.0, res.getNeedsBudget());
        assertEquals(42L, existing.getId());
        assertEquals(50000.0, existing.getNeedsBudget());
        verify(budgetRepository, times(1)).save(existing);
    }

    @Test
    void concurrentUpsertRequests_serializeCleanlyAndHandleConstraintRace() throws Exception {
        Budget stored = new Budget();
        stored.setId(1L);
        stored.setEmail("alice@example.com");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        AtomicInteger callCount = new AtomicInteger(0);
        when(budgetRepository.findFirstByEmailOrderByIdDesc("alice@example.com"))
                .thenAnswer(inv -> callCount.getAndIncrement() == 0 ? Optional.empty() : Optional.of(stored));
        when(budgetRepository.save(any(Budget.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"))
                .thenAnswer(inv -> inv.getArgument(0));

        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    BudgetPlanResponse r = budgetService.upsertBudget("alice@example.com");
                    assertEquals(50000.0, r.getNeedsBudget());
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        assertTrue(done.await(5, TimeUnit.SECONDS));
        pool.shutdown();
    }
}
