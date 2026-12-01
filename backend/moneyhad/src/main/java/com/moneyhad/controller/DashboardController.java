package com.moneyhad.controller;

import com.moneyhad.dto.AiInsightsResponse;
import com.moneyhad.dto.BudgetResponse;
import com.moneyhad.dto.SuggestionResponse;
import com.moneyhad.service.AiInsightsService;
import com.moneyhad.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final UserService userService;
    private final AiInsightsService aiInsightsService;

    public DashboardController(UserService userService, AiInsightsService aiInsightsService) {
        this.userService = userService;
        this.aiInsightsService = aiInsightsService;
    }

    @GetMapping
    public BudgetResponse getDashboard(Authentication authentication) {
        String email = authentication.getName();
        return userService.getDashboard(email);
    }

    @GetMapping("/suggestion")
    public SuggestionResponse getSuggestion(Authentication authentication) {
        String email = authentication.getName();
        return userService.getSuggestion(email);
    }

    @GetMapping("/insights")
    public AiInsightsResponse getAiInsights(
            Authentication authentication,
            @RequestParam(defaultValue = "false") boolean refresh,
            @RequestParam(defaultValue = "false") boolean consent) {
        String email = authentication.getName();
        return aiInsightsService.getInsightsForUser(email, refresh, consent);
    }

    @GetMapping("/ai-insights")
    public AiInsightsResponse getAiInsightsAlias(
            Authentication authentication,
            @RequestParam(defaultValue = "false") boolean refresh,
            @RequestParam(defaultValue = "false") boolean consent) {
        return aiInsightsService.getInsightsForUser(authentication.getName(), refresh, consent);
    }
}
