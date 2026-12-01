package com.moneyhad.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moneyhad.dto.AnonymizedFinancialSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GeminiServiceTest {

    private ObjectMapper objectMapper;
    private AnonymizedFinancialSummary sampleSummary;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        sampleSummary = AnonymizedFinancialSummary.builder()
                .currency("INR")
                .currentMonth(11)
                .currentYear(2026)
                .monthlyIncome(70000)
                .currentMonthExpenses(35000)
                .remainingBalance(35000)
                .previousMonthExpenses(30000)
                .spendingTrendPercent(16.7)
                .spendingTrendDirection("INCREASED")
                .categoryWiseExpenses(Map.of("Food", 15000.0, "Rent", 20000.0))
                .largestSpendingCategory("Rent")
                .largestCategoryAmount(20000)
                .build();
    }

    @Test
    void missingApiKey_returnsUnavailableWithoutHttpCall() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiService service = new GeminiService(builder.build(), objectMapper, "", "gemini-2.5-flash");

        GeminiService.GeminiResult result = service.generateFinancialInsights(sampleSummary);

        assertFalse(result.isAvailable());
        assertTrue(result.getErrorReason().contains("not configured"));
        server.verify();
    }

    @Test
    void validApiKey_parsesStructuredGeminiResponse() throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiService service = new GeminiService(builder.build(), objectMapper, "test-key-123", "gemini-2.5-flash");

        String innerJson = """
                {
                  "summary": "You spent ₹35,000 out of ₹70,000 this month, leaving ₹35,000.",
                  "spendingObservations": ["Rent is your largest expense at ₹20,000."],
                  "savingsRecommendations": ["Save ₹14,000 monthly toward your goal."],
                  "budgetingTips": ["Keep Food below ₹12,000 next month."]
                }
                """;
        String geminiEnvelope = objectMapper.writeValueAsString(Map.of(
                "candidates", java.util.List.of(
                        Map.of("content", Map.of("parts", java.util.List.of(Map.of("text", innerJson))))
                )
        ));

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key-123"))
                .andExpect(content().string(containsString("70000")))
                .andExpect(content().string(not(containsString("@gmail.com"))))
                .andRespond(withSuccess(geminiEnvelope, MediaType.APPLICATION_JSON));

        GeminiService.GeminiResult result = service.generateFinancialInsights(sampleSummary);

        assertTrue(result.isAvailable());
        assertEquals("gemini-2.5-flash", result.getModel());
        assertTrue(result.getSummary().contains("₹35,000"));
        assertEquals(1, result.getSpendingObservations().size());
        assertEquals(1, result.getSavingsRecommendations().size());
        assertEquals(1, result.getBudgetingTips().size());
        server.verify();
    }

    @Test
    void invalidApiKey_returnsAuthenticationUnavailable() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiService service = new GeminiService(builder.build(), objectMapper, "bad-key", "gemini-2.5-flash");

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        GeminiService.GeminiResult result = service.generateFinancialInsights(sampleSummary);

        assertFalse(result.isAvailable());
        assertTrue(result.getErrorReason().toLowerCase().contains("authentication"));
        server.verify();
    }

    @Test
    void quotaExceeded_returnsRateLimitUnavailableAfterRetries() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiService service = new GeminiService(builder.build(), objectMapper, "test-key", "gemini-2.5-flash");

        server.expect(times(3), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        GeminiService.GeminiResult result = service.generateFinancialInsights(sampleSummary);

        assertFalse(result.isAvailable());
        assertTrue(result.getErrorReason().toLowerCase().contains("quota"));
        server.verify();
    }

    @Test
    void apiUnavailable_handlesServerErrorAndNetworkFailure() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiService service = new GeminiService(builder.build(), objectMapper, "test-key", "gemini-2.5-flash");

        server.expect(times(3), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        GeminiService.GeminiResult result = service.generateFinancialInsights(sampleSummary);
        assertFalse(result.isAvailable());
        assertTrue(result.getErrorReason().toLowerCase().contains("unavailable"));

        server.reset();
        server.expect(times(3), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(req -> { throw new ResourceAccessException("Connection timed out"); });

        GeminiService.GeminiResult timeoutResult = service.generateFinancialInsights(sampleSummary);
        assertFalse(timeoutResult.isAvailable());
        assertTrue(timeoutResult.getErrorReason().toLowerCase().contains("timed out"));
    }

    @Test
    void modelNotFound_fallsBackToSecondaryFlashModel() throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiService service = new GeminiService(builder.build(), objectMapper, "test-key", "gemini-unavailable-model");

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-unavailable-model:generateContent"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        String innerJson = """
                {
                  "summary": "Fallback model response.",
                  "spendingObservations": ["Obs"],
                  "savingsRecommendations": ["Rec"],
                  "budgetingTips": ["Tip"]
                }
                """;
        String envelope = objectMapper.writeValueAsString(Map.of(
                "candidates", java.util.List.of(
                        Map.of("content", Map.of("parts", java.util.List.of(Map.of("text", innerJson))))
                )
        ));
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withSuccess(envelope, MediaType.APPLICATION_JSON));

        GeminiService.GeminiResult result = service.generateFinancialInsights(sampleSummary);

        assertTrue(result.isAvailable());
        assertEquals("gemini-2.5-flash", result.getModel());
        server.verify();
    }
}
