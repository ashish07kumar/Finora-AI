package com.moneyhad.service;

import com.moneyhad.dto.AiChatRequest;
import com.moneyhad.dto.AiChatResponse;
import com.moneyhad.dto.AnonymizedFinancialSummary;
import com.moneyhad.entity.AiConversation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiChatServiceTest {

    @Mock private FinancialContextService contextService;
    @Mock private AiPromptService promptService;
    @Mock private AiConversationService conversationService;
    @Mock private GeminiService geminiService;

    private AiChatService chatService;

    @BeforeEach
    void setUp() {
        chatService = new AiChatService(contextService, promptService, conversationService, geminiService);
    }

    @Test
    void chatWithoutConsent_doesNotCallGemini() {
        AiChatRequest req = new AiChatRequest();
        req.setMessage("Where am I overspending?");
        req.setConsent(false);

        AiChatResponse res = chatService.chat("alice@example.com", req);

        assertEquals("CONSENT_REQUIRED", res.getSource());
        assertFalse(res.isAiGenerated());
        verifyNoInteractions(geminiService);
    }

    @Test
    void chatWithConsent_callsGeminiAndPersistsExchange() {
        AiChatRequest req = new AiChatRequest();
        req.setMessage("How can I save ₹5,000?");
        req.setConsent(true);

        AiConversation conv = new AiConversation();
        conv.setId(5L);
        conv.setTitle("How can I save ₹5,000?");

        AnonymizedFinancialSummary summary = AnonymizedFinancialSummary.builder()
                .monthlyIncome(60000).currentMonthExpenses(30000).remainingBalance(30000).build();

        when(conversationService.resolveOwnedConversation("alice@example.com", null, "How can I save ₹5,000?"))
                .thenReturn(conv);
        when(contextService.getSummaryForUser("alice@example.com")).thenReturn(summary);
        when(contextService.toJsonContext(summary)).thenReturn("{}");
        when(promptService.buildCopilotSystemInstruction("{}")).thenReturn("system");
        when(conversationService.getRecentHistory(conv, 10)).thenReturn(List.of());
        when(geminiService.generateChatResponse(eq("system"), anyList()))
                .thenReturn(GeminiService.ChatResult.success("Reduce dining out by ₹5,000.", "gemini-2.5-flash"));

        AiChatResponse res = chatService.chat("alice@example.com", req);

        assertTrue(res.isAiGenerated());
        assertEquals("GEMINI_AI", res.getSource());
        assertEquals(5L, res.getConversationId());
        assertTrue(res.getDisclaimer().contains("Not professional financial advice"));
        verify(conversationService).appendExchange(conv, "How can I save ₹5,000?", "Reduce dining out by ₹5,000.");
    }
}
