package com.moneyhad.controller;

import com.moneyhad.dto.FinancialIntelligenceResponse;
import com.moneyhad.service.FinancialIntelligenceService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/intelligence")
public class IntelligenceController {

    private final FinancialIntelligenceService intelligenceService;

    public IntelligenceController(FinancialIntelligenceService intelligenceService) {
        this.intelligenceService = intelligenceService;
    }

    @GetMapping("/overview")
    public FinancialIntelligenceResponse getOverview(Authentication authentication) {
        return intelligenceService.analyze(authentication.getName());
    }
}
