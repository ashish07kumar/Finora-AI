package com.moneyhad.service;

import com.moneyhad.dto.AiConversationDto;
import com.moneyhad.dto.AiMessageDto;
import com.moneyhad.entity.AiConversation;
import com.moneyhad.entity.AiMessage;
import com.moneyhad.entity.User;
import com.moneyhad.repository.AiConversationRepository;
import com.moneyhad.repository.AiMessageRepository;
import com.moneyhad.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Manages AI Copilot conversations and messages with strict user ownership checks.
 */
@Service
public class AiConversationService {

    private final AiConversationRepository conversationRepository;
    private final AiMessageRepository messageRepository;
    private final UserRepository userRepository;

    public AiConversationService(
            AiConversationRepository conversationRepository,
            AiMessageRepository messageRepository,
            UserRepository userRepository) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    public List<AiConversationDto> listConversations(String email) {
        User user = requireUser(email);
        return conversationRepository.findByUserOrderByUpdatedAtDesc(user).stream()
                .map(c -> new AiConversationDto(
                        c.getId(),
                        c.getTitle(),
                        c.getCreatedAt().toString(),
                        c.getUpdatedAt().toString()
                ))
                .toList();
    }

    @Transactional
    public AiConversationDto createConversation(String email, String title) {
        User user = requireUser(email);
        AiConversation conv = new AiConversation();
        conv.setUser(user);
        conv.setTitle((title != null && !title.isBlank()) ? truncateTitle(title) : "New Financial Chat");
        conv = conversationRepository.save(conv);
        return new AiConversationDto(conv.getId(), conv.getTitle(), conv.getCreatedAt().toString(), conv.getUpdatedAt().toString());
    }

    public List<AiMessageDto> getMessages(String email, Long conversationId) {
        User user = requireUser(email);
        AiConversation conv = conversationRepository.findByIdAndUser(conversationId, user)
                .orElseThrow(() -> new SecurityException("Conversation not found or access denied"));
        return messageRepository.findByConversationOrderByCreatedAtAsc(conv).stream()
                .map(m -> new AiMessageDto(m.getId(), m.getRole(), m.getContent(), m.getCreatedAt().toString()))
                .toList();
    }

    @Transactional
    public AiConversationDto renameConversation(String email, Long conversationId, String newTitle) {
        User user = requireUser(email);
        AiConversation conv = conversationRepository.findByIdAndUser(conversationId, user)
                .orElseThrow(() -> new SecurityException("Conversation not found or access denied"));
        if (newTitle == null || newTitle.isBlank()) {
            throw new IllegalArgumentException("Conversation title cannot be empty");
        }
        conv.setTitle(truncateTitle(newTitle));
        conv.setUpdatedAt(Instant.now());
        conv = conversationRepository.save(conv);
        return new AiConversationDto(conv.getId(), conv.getTitle(), conv.getCreatedAt().toString(), conv.getUpdatedAt().toString());
    }

    @Transactional
    public void deleteConversation(String email, Long conversationId) {
        User user = requireUser(email);
        AiConversation conv = conversationRepository.findByIdAndUser(conversationId, user)
                .orElseThrow(() -> new SecurityException("Conversation not found or access denied"));
        conversationRepository.delete(conv);
    }

    AiConversation resolveOwnedConversation(String email, Long conversationId, String firstMessage) {
        User user = requireUser(email);
        if (conversationId != null) {
            return conversationRepository.findByIdAndUser(conversationId, user)
                    .orElseThrow(() -> new SecurityException("Conversation not found or access denied"));
        }
        AiConversation conv = new AiConversation();
        conv.setUser(user);
        conv.setTitle(truncateTitle(firstMessage));
        return conversationRepository.save(conv);
    }

    @Transactional
    void appendExchange(AiConversation conv, String userText, String assistantText) {
        AiMessage uMsg = new AiMessage();
        uMsg.setConversation(conv);
        uMsg.setRole("user");
        uMsg.setContent(userText);
        messageRepository.save(uMsg);

        AiMessage aMsg = new AiMessage();
        aMsg.setConversation(conv);
        aMsg.setRole("assistant");
        aMsg.setContent(assistantText);
        messageRepository.save(aMsg);

        conv.setUpdatedAt(Instant.now());
        conversationRepository.save(conv);
    }

    List<AiMessage> getRecentHistory(AiConversation conv, int maxMessages) {
        List<AiMessage> all = messageRepository.findByConversationOrderByCreatedAtAsc(conv);
        if (all.size() <= maxMessages) {
            return all;
        }
        return all.subList(all.size() - maxMessages, all.size());
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private String truncateTitle(String text) {
        if (text == null || text.isBlank()) return "New Financial Chat";
        String clean = text.trim().replaceAll("\\s+", " ");
        return clean.length() > 60 ? clean.substring(0, 57) + "..." : clean;
    }
}
