package com.moneyhad.controller;

import com.moneyhad.dto.AiInsightsResponse;
import com.moneyhad.dto.SuggestionResponse;
import com.moneyhad.service.AiInsightsService;
import com.moneyhad.service.JwtService;
import com.moneyhad.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DashboardController.class)
@AutoConfigureMockMvc(addFilters = true)
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private AiInsightsService aiInsightsService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void unauthenticatedRequest_isRejected() throws Exception {
        mockMvc.perform(get("/api/dashboard/insights"))
                .andExpect(status().is4xxClientError());

        mockMvc.perform(get("/api/dashboard/suggestion"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = "alice@example.com")
    void authenticatedRequest_isolatesDataToAuthenticatedUser() throws Exception {
        AiInsightsResponse mockInsights = AiInsightsResponse.builder()
                .summary("Alice AI summary")
                .spendingObservations(List.of("Obs 1"))
                .savingsRecommendations(List.of("Rec 1"))
                .budgetingTips(List.of("Tip 1"))
                .source("GEMINI_AI")
                .aiGenerated(true)
                .model("gemini-2.5-flash")
                .build();

        when(aiInsightsService.getInsightsForUser("alice@example.com", false, true))
                .thenReturn(mockInsights);

        mockMvc.perform(get("/api/dashboard/insights").param("consent", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary").value("Alice AI summary"))
                .andExpect(jsonPath("$.aiGenerated").value(true));

        verify(aiInsightsService).getInsightsForUser("alice@example.com", false, true);
    }

    @Test
    @WithMockUser(username = "bob@example.com")
    void suggestionEndpoint_preservesBackwardCompatibility() throws Exception {
        when(userService.getSuggestion("bob@example.com"))
                .thenReturn(new SuggestionResponse("Bob Gemini suggestion"));

        mockMvc.perform(get("/api/dashboard/suggestion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestion").value("Bob Gemini suggestion"));
    }
}
