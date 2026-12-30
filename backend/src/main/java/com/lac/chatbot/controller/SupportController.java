package com.lac.chatbot.controller;

import com.lac.chatbot.dto.AdminDtos.SupportCreateRequest;
import com.lac.chatbot.dto.AdminDtos.SupportRequestDto;
import com.lac.chatbot.dto.AdminDtos.SupportUpdateRequest;
import com.lac.chatbot.security.SecurityUtils;
import com.lac.chatbot.security.UserPrincipal;
import com.lac.chatbot.service.SupportRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SupportController {

    private final SupportRequestService supportService;

    public SupportController(SupportRequestService supportService) {
        this.supportService = supportService;
    }

    @GetMapping("/support")
    public ResponseEntity<List<SupportRequestDto>> getMyTickets() {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(supportService.getUserRequests(principal.getId()));
    }

    @PostMapping("/support")
    public ResponseEntity<SupportRequestDto> createTicket(@Valid @RequestBody SupportCreateRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supportService.createRequest(principal.getId(), request));
    }

    @GetMapping("/admin/support")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SupportRequestDto>> getAllTickets() {
        return ResponseEntity.ok(supportService.getAllRequests());
    }

    @PutMapping("/admin/support/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupportRequestDto> updateTicket(
            @PathVariable Long id,
            @Valid @RequestBody SupportUpdateRequest request
    ) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(supportService.updateRequest(id, request, principal.getId(), principal.getEmail()));
    }
}
