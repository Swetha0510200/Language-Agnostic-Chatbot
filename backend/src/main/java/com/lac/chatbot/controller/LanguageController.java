package com.lac.chatbot.controller;

import com.lac.chatbot.dto.AdminDtos.CreateLanguageRequest;
import com.lac.chatbot.dto.AdminDtos.LanguageDto;
import com.lac.chatbot.dto.AdminDtos.UpdateLanguageRequest;
import com.lac.chatbot.service.LanguageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class LanguageController {

    private final LanguageService languageService;

    public LanguageController(LanguageService languageService) {
        this.languageService = languageService;
    }

    @GetMapping("/languages/public")
    public ResponseEntity<List<LanguageDto>> getPublicLanguages() {
        return ResponseEntity.ok(languageService.getActiveLanguages());
    }

    @GetMapping("/admin/languages")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<LanguageDto>> getAllLanguages() {
        return ResponseEntity.ok(languageService.getAllLanguages());
    }

    @PostMapping("/admin/languages")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<LanguageDto> createLanguage(@Valid @RequestBody CreateLanguageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(languageService.createLanguage(request));
    }

    @PutMapping("/admin/languages/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<LanguageDto> updateLanguage(
            @PathVariable Long id,
            @RequestBody UpdateLanguageRequest request
    ) {
        return ResponseEntity.ok(languageService.updateLanguage(id, request));
    }
}
