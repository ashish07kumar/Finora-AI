package com.moneyhad.service;

import com.moneyhad.dto.AiChatRequest;
import com.moneyhad.dto.AiChatResponse;
import com.moneyhad.dto.AnonymizedFinancialSummary;
import com.moneyhad.entity.AiConversation;
import com.moneyhad.entity.AiMessage;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Handles conversational AI Financial Copilot requests with consent checks,
 * token-capped history, Gemini integration, and explicit fallback.
 */
@Service
public class AiChatService {

    private static final int MAX_HISTORY_MESSAGES = 10;
    private static final String DISCLAIMER =
            "AI-generated financial guidance for informational purposes. Not professional financial advice.";

    private final FinancialContextService financialContextService;
    private final AiPromptService aiPromptService;
    private final AiConversationService conversationService;
    private final GeminiService geminiService;

    public AiChatService(
            FinancialContextService financialContextService,
            AiPromptService aiPromptService,
            AiConversationService conversationService,
            GeminiService geminiService) {
        this.financialContextService = financialContextService;
        this.aiPromptService = aiPromptService;
        this.conversationService = conversationService;
        this.geminiService = geminiService;
    }

    public AiChatResponse chat(String email, AiChatRequest request) {
        if (request == null || request.getMessage() == null || request.getMessage().isBlank()) {
            throw new IllegalArgumentException("Message cannot be empty");
        }
        if (!request.isConsent()) {
            return AiChatResponse.builder()
                    .reply("Consent is required before sending your anonymized financial summary to Google Gemini AI. Please accept the AI privacy notice to continue.")
                    .source("CONSENT_REQUIRED")
                    .aiGenerated(false)
                    .disclaimer(DISCLAIMER)
                    .timestamp(Instant.now().toString())
                    .build();
        }

        String userMessage = request.getMessage().trim();
        AiConversation conversation = conversationService.resolveOwnedConversation(
                email, request.getConversationId(), userMessage);

        AnonymizedFinancialSummary summary = financialContextService.getSummaryForUser(email);
        String contextJson = financialContextService.toJsonContext(summary);
        String systemInstruction = aiPromptService.buildCopilotSystemInstruction(contextJson);

        List<AiMessage> history = conversationService.getRecentHistory(conversation, MAX_HISTORY_MESSAGES);
        List<Map<String, Object>> contents = new ArrayList<>();
        for (AiMessage m : history) {
            String geminiRole = "assistant".equalsIgnoreCase(m.getRole()) ? "model" : "user";
            contents.add(Map.of(
                    "role", geminiRole,
                    "parts", List.of(Map.of("text", m.getContent()))
            ));
        }
        contents.add(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", userMessage))
        ));

        GeminiService.ChatResult result = geminiService.generateChatResponse(systemInstruction, contents);

        String reply;
        String source;
        boolean aiGenerated;
        String model;

        if (result.isAvailable()) {
            reply = result.getReply();
            source = "GEMINI_AI";
            aiGenerated = true;
            model = result.getModel();
        } else {
            reply = buildFallbackReply(summary, result.getErrorReason());
            source = "RULE_BASED_FALLBACK";
            aiGenerated = false;
            model = null;
        }

        conversationService.appendExchange(conversation, userMessage, reply);

        return AiChatResponse.builder()
                .conversationId(conversation.getId())
                .conversationTitle(conversation.getTitle())
                .reply(reply)
                .source(source)
                .aiGenerated(aiGenerated)
                .model(model)
                .disclaimer(DISCLAIMER)
                .timestamp(Instant.now().toString())
                .build();
    }

    private String buildFallbackReply(AnonymizedFinancialSummary s, String reason) {
        if (s == null) {
            return "Gemini AI is currently unavailable (" + reason + ") and your financial summary could not be loaded.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("**Rule-Based Fallback** (Gemini AI unavailable: ").append(reason).append(")\n\n");
        sb.append("Based on your current month data:\n");
        sb.append("- **Monthly Income:** ₹").append(String.format("%,.0f", s.getMonthlyIncome())).append("\n");
        sb.append("- **Current Month Expenses:** ₹").append(String.format("%,.0f", s.getCurrentMonthExpenses())).append("\n");
        sb.append("- **Remaining Balance:** ₹").append(String.format("%,.0f", s.getRemainingBalance())).append("\n");
        if (s.getLargestSpendingCategory() != null) {
            sb.append("- **Top Category:** ").append(s.getLargestSpendingCategory())
              .append(" (₹").append(String.format("%,.0f", s.getLargestCategoryAmount())).append(")\n");
        }
        if (s.getSavingsRatePercent() != null) {
            sb.append("- **Current Savings Rate:** ").append(s.getSavingsRatePercent()).append("%\n");
        }
        return sb.toString();
    }
}
