package com.moneyhad.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class AiConversationDto {
    private Long id;
    private String title;
    private String createdAt;
    private String updatedAt;
}
