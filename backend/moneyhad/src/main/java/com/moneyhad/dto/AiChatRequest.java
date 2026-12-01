package com.moneyhad.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AiChatRequest {
    private Long conversationId;
    private String message;
    private boolean consent;
}
