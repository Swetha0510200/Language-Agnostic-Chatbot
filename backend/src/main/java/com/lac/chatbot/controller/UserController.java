package com.lac.chatbot.controller;

import com.lac.chatbot.dto.AuthDtos.ChangePasswordRequest;
import com.lac.chatbot.dto.AuthDtos.UpdateProfileRequest;
import com.lac.chatbot.dto.AuthDtos.UserSummaryDto;
import com.lac.chatbot.security.SecurityUtils;
import com.lac.chatbot.security.UserPrincipal;
import com.lac.chatbot.service.ChatService;
import com.lac.chatbot.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;
    private final ChatService chatService;

    public UserController(UserService userService, ChatService chatService) {
        this.userService = userService;
        this.chatService = chatService;
    }

    @GetMapping("/profile")
    public ResponseEntity<UserSummaryDto> getProfile() {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(userService.getProfile(principal.getId()));
    }

    @PutMapping("/profile")
    public ResponseEntity<UserSummaryDto> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(userService.updateProfile(principal.getId(), request));
    }

    @PostMapping("/password")
    public ResponseEntity<Map<String, String>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        userService.changePassword(principal.getId(), request);
        return ResponseEntity.ok(Map.of("message", "Password updated successfully."));
    }

    @DeleteMapping("/conversations")
    public ResponseEntity<Map<String, Object>> clearAllConversations() {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        int deleted = chatService.deleteAllUserConversations(principal.getId(), principal.getEmail());
        return ResponseEntity.ok(Map.of("deletedCount", deleted, "message", "Cleared all private conversations."));
    }
}
