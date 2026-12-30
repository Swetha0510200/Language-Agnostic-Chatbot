package com.lac.chatbot.controller;

import com.lac.chatbot.security.SecurityUtils;
import com.lac.chatbot.security.UserPrincipal;
import com.lac.chatbot.service.UserMemoryService;
import com.lac.chatbot.service.UserMemoryService.UserMemoryDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/memory")
public class UserMemoryController {

    private final UserMemoryService memoryService;

    public UserMemoryController(UserMemoryService memoryService) {
        this.memoryService = memoryService;
    }

    @GetMapping
    public ResponseEntity<List<UserMemoryDto>> list() {
        UserPrincipal user = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(memoryService.listMemories(user.getId()));
    }

    @PostMapping
    public ResponseEntity<UserMemoryDto> createOrUpdate(@RequestBody Map<String, String> body) {
        UserPrincipal user = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(memoryService.upsertMemory(user.getId(), body.get("key"), body.get("value")));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserMemoryDto> update(@PathVariable Long id, @RequestBody Map<String, String> body) {
        UserPrincipal user = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(memoryService.updateMemoryById(id, user.getId(), body.get("key"), body.get("value")));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(@PathVariable Long id) {
        UserPrincipal user = SecurityUtils.requireCurrentUser();
        memoryService.deleteMemory(id, user.getId());
        return ResponseEntity.ok(Map.of("message", "Memory removed."));
    }

    @DeleteMapping
    public ResponseEntity<Map<String, String>> clearAll() {
        UserPrincipal user = SecurityUtils.requireCurrentUser();
        memoryService.clearAllMemories(user.getId());
        return ResponseEntity.ok(Map.of("message", "All personal memory cleared."));
    }
}
