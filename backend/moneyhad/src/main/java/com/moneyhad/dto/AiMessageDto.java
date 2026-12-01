package com.moneyhad.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class AiMessageDto {
    private Long id;
    private String role;
    private String content;
    private String createdAt;
}
