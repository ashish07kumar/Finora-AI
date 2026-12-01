package com.moneyhad.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiChatResponse {
    private Long conversationId;
    private String conversationTitle;
    private String reply;
    private String source;
    private boolean aiGenerated;
    private String model;
    private String disclaimer;
    private String timestamp;
}
