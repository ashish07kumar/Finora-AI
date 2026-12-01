package com.moneyhad.repository;

import com.moneyhad.entity.AiConversation;
import com.moneyhad.entity.AiMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiMessageRepository extends JpaRepository<AiMessage, Long> {
    List<AiMessage> findByConversationOrderByCreatedAtAsc(AiConversation conversation);
    void deleteByConversation(AiConversation conversation);
}
