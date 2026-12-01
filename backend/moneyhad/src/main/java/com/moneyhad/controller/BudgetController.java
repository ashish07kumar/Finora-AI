package com.moneyhad.controller;

import com.moneyhad.dto.BudgetPlanResponse;
import com.moneyhad.service.BudgetService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/budget")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    /**
     * Read-only budget plan endpoint for dashboard rendering (never writes to DB).
     */
    @GetMapping("/plan")
    public BudgetPlanResponse getBudgetPlan(Authentication authentication) {
        return budgetService.getBudgetPlan(authentication.getName());
    }

    /**
     * Explicit write/upsert endpoint to create or update the user's 50-30-20 budget.
     */
    @PostMapping("/generate")
    public BudgetPlanResponse upsertBudget(Authentication authentication) {
        return budgetService.upsertBudget(authentication.getName());
    }

    /**
     * Backward-compatible GET endpoint. Uses authenticated user identity when available
     * and avoids inserting duplicate rows on repeated dashboard loads.
     */
    @GetMapping("/generate")
    public BudgetPlanResponse generateBudget(
            Authentication authentication,
            @RequestParam(required = false) String email) {
        String targetEmail = (authentication != null && authentication.getName() != null)
                ? authentication.getName()
                : email;
        return budgetService.generateBudget(targetEmail);
    }
}
