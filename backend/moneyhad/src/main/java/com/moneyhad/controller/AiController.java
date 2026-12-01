package com.moneyhad.controller;

import com.moneyhad.dto.AiChatRequest;
import com.moneyhad.dto.AiChatResponse;
import com.moneyhad.dto.AiConversationDto;
import com.moneyhad.dto.AiInsightsResponse;
import com.moneyhad.dto.AiMessageDto;
import com.moneyhad.service.AiChatService;
import com.moneyhad.service.AiConversationService;
import com.moneyhad.service.AiInsightsService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiChatService aiChatService;
    private final AiConversationService conversationService;
    private final AiInsightsService aiInsightsService;

    public AiController(
            AiChatService aiChatService,
            AiConversationService conversationService,
            AiInsightsService aiInsightsService) {
        this.aiChatService = aiChatService;
        this.conversationService = conversationService;
        this.aiInsightsService = aiInsightsService;
    }

    @PostMapping("/chat")
    public AiChatResponse chat(
            @RequestBody AiChatRequest request,
            Authentication authentication) {
        return aiChatService.chat(authentication.getName(), request);
    }

    @GetMapping("/conversations")
    public List<AiConversationDto> getConversations(Authentication authentication) {
        return conversationService.listConversations(authentication.getName());
    }

    @PostMapping("/conversations")
    public AiConversationDto createConversation(
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String title = body != null ? body.get("title") : null;
        return conversationService.createConversation(authentication.getName(), title);
    }

    @GetMapping("/conversations/{id}/messages")
    public List<AiMessageDto> getMessages(
            @PathVariable Long id,
            Authentication authentication) {
        return conversationService.getMessages(authentication.getName(), id);
    }

    @PatchMapping("/conversations/{id}")
    public AiConversationDto renameConversation(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        String title = body != null ? body.get("title") : null;
        return conversationService.renameConversation(authentication.getName(), id, title);
    }

    @DeleteMapping("/conversations/{id}")
    public Map<String, String> deleteConversation(
            @PathVariable Long id,
            Authentication authentication) {
        conversationService.deleteConversation(authentication.getName(), id);
        return Map.of("message", "Conversation deleted");
    }

    @PostMapping("/refresh")
    public AiInsightsResponse refreshInsights(
            @RequestParam(defaultValue = "true") boolean consent,
            Authentication authentication) {
        return aiInsightsService.getInsightsForUser(authentication.getName(), true, consent);
    }
}
