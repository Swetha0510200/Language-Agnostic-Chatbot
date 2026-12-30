package com.lac.chatbot.controller;

import com.lac.chatbot.dto.AdminDtos.FaqDto;
import com.lac.chatbot.dto.AdminDtos.FaqRequest;
import com.lac.chatbot.security.SecurityUtils;
import com.lac.chatbot.security.UserPrincipal;
import com.lac.chatbot.service.FaqService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class FaqController {

    private final FaqService faqService;

    public FaqController(FaqService faqService) {
        this.faqService = faqService;
    }

    @GetMapping("/faqs/public")
    public ResponseEntity<List<FaqDto>> getPublicFaqs() {
        return ResponseEntity.ok(faqService.getPublicFaqs());
    }

    @GetMapping("/admin/faqs")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<FaqDto>> getAllFaqs() {
        return ResponseEntity.ok(faqService.getAllFaqs());
    }

    @PostMapping("/admin/faqs")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FaqDto> createFaq(@Valid @RequestBody FaqRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(faqService.createFaq(request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/admin/faqs/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FaqDto> updateFaq(@PathVariable Long id, @Valid @RequestBody FaqRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(faqService.updateFaq(id, request, principal.getId(), principal.getEmail()));
    }

    @DeleteMapping("/admin/faqs/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> deleteFaq(@PathVariable Long id) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        faqService.deleteFaq(id, principal.getId(), principal.getEmail());
        return ResponseEntity.ok(Map.of("message", "FAQ deleted successfully."));
    }
}
