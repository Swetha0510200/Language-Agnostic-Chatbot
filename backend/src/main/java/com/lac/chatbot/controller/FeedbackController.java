package com.lac.chatbot.controller;

import com.lac.chatbot.dto.AdminDtos.FeedbackCreateRequest;
import com.lac.chatbot.dto.AdminDtos.FeedbackDto;
import com.lac.chatbot.dto.AdminDtos.FeedbackUpdateRequest;
import com.lac.chatbot.security.SecurityUtils;
import com.lac.chatbot.security.UserPrincipal;
import com.lac.chatbot.service.FeedbackService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping("/feedback")
    public ResponseEntity<FeedbackDto> submitFeedback(@Valid @RequestBody FeedbackCreateRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(feedbackService.submitFeedback(principal.getId(), request));
    }

    @GetMapping("/admin/feedback")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<FeedbackDto>> listAllFeedback() {
        return ResponseEntity.ok(feedbackService.getAllFeedback());
    }

    @PutMapping("/admin/feedback/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FeedbackDto> reviewFeedback(
            @PathVariable Long id,
            @Valid @RequestBody FeedbackUpdateRequest request
    ) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(feedbackService.reviewFeedback(id, request, principal.getId(), principal.getEmail()));
    }
}
