package com.lac.chatbot.controller;

import com.lac.chatbot.dto.AdminDtos.SystemStatusDto;
import com.lac.chatbot.service.SettingsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final SettingsService settingsService;

    public HealthController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "Language Agnostic Chatbot API",
                "timestamp", Instant.now().toString()
        ));
    }

    @GetMapping("/system/status")
    public ResponseEntity<SystemStatusDto> systemStatus() {
        return ResponseEntity.ok(settingsService.getSystemStatus());
    }
}
