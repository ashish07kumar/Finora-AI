package com.moneyhad.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final String emailProvider;

    public HealthController(@Value("${email.provider:smtp}") String emailProvider) {
        this.emailProvider = emailProvider;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "finora-ai",
                "emailProvider", emailProvider,
                "timestamp", Instant.now().toString()
        ));
    }
}
