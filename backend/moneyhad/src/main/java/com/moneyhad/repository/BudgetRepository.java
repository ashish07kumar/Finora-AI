package com.moneyhad.repository;

import com.moneyhad.entity.Budget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    /**
     * Deterministic lookup that safely returns the most recent budget record
     * even when historical duplicate rows exist for the same email.
     */
    Optional<Budget> findFirstByEmailOrderByIdDesc(String email);

    /**
     * Returns all budget records for an email ordered newest-first (for reconciliation/tests).
     */
    List<Budget> findAllByEmailOrderByIdDesc(String email);
}
