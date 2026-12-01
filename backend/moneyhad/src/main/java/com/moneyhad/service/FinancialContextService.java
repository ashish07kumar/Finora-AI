package com.moneyhad.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moneyhad.dto.AnonymizedFinancialSummary;
import com.moneyhad.entity.User;
import com.moneyhad.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.YearMonth;

/**
 * Builds strictly anonymized financial context for AI Financial Copilot prompts.
 * Never includes PII (names, emails, passwords, OTPs, JWTs, or raw descriptions).
 */
@Service
public class FinancialContextService {

    private final UserRepository userRepository;
    private final AiInsightsService aiInsightsService;
    private final ObjectMapper objectMapper;

    public FinancialContextService(
            UserRepository userRepository,
            AiInsightsService aiInsightsService,
            ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.aiInsightsService = aiInsightsService;
        this.objectMapper = objectMapper;
    }

    public AnonymizedFinancialSummary getSummaryForUser(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return null;
        }
        return aiInsightsService.buildAnonymizedSummary(user, YearMonth.now());
    }

    public String toJsonContext(AnonymizedFinancialSummary summary) {
        if (summary == null) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(summary);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }
}
