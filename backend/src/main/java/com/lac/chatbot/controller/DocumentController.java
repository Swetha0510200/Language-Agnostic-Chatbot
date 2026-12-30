package com.lac.chatbot.controller;

import com.lac.chatbot.dto.DocumentDtos.DocumentChunkDto;
import com.lac.chatbot.dto.DocumentDtos.DocumentDto;
import com.lac.chatbot.dto.DocumentDtos.UpdateDocumentRequest;
import com.lac.chatbot.security.SecurityUtils;
import com.lac.chatbot.security.UserPrincipal;
import com.lac.chatbot.service.DocumentProcessingService;
import com.lac.chatbot.service.StarterKnowledgeBaseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/documents")
@PreAuthorize("hasRole('ADMIN')")
public class DocumentController {

    private final DocumentProcessingService documentService;
    private final StarterKnowledgeBaseService starterKnowledgeBaseService;

    public DocumentController(
            DocumentProcessingService documentService,
            StarterKnowledgeBaseService starterKnowledgeBaseService
    ) {
        this.documentService = documentService;
        this.starterKnowledgeBaseService = starterKnowledgeBaseService;
    }

    @GetMapping
    public ResponseEntity<List<DocumentDto>> listAllDocuments() {
        return ResponseEntity.ok(documentService.getAllDocuments());
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentDto> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "sourceOrganization", required = false) String sourceOrganization,
            @RequestParam(value = "sourceUrl", required = false) String sourceUrl,
            @RequestParam(value = "languageCode", defaultValue = "en") String languageCode,
            @RequestParam(value = "category", defaultValue = "General") String category,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "verified", defaultValue = "true") boolean verified
    ) {
        UserPrincipal admin = SecurityUtils.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED).body(
                documentService.uploadDocument(
                        file, title, sourceOrganization, sourceUrl, languageCode,
                        category, description, verified, admin.getId()
                )
        );
    }

    @GetMapping("/{id}/chunks")
    public ResponseEntity<List<DocumentChunkDto>> getDocumentChunks(@PathVariable Long id) {
        return ResponseEntity.ok(documentService.getDocumentChunks(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DocumentDto> updateDocument(
            @PathVariable Long id,
            @RequestBody UpdateDocumentRequest request
    ) {
        UserPrincipal admin = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(documentService.updateDocument(id, request, admin.getId(), admin.getEmail()));
    }

    @PostMapping("/{id}/reindex")
    public ResponseEntity<DocumentDto> reindexDocument(@PathVariable Long id) {
        UserPrincipal admin = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(documentService.reindexDocument(id, admin.getId(), admin.getEmail()));
    }

    @PostMapping("/import-starter")
    public ResponseEntity<Map<String, Object>> importStarterCorpus() {
        UserPrincipal admin = SecurityUtils.requireCurrentUser();
        int imported = starterKnowledgeBaseService.importStarterDocuments(admin.getId());
        return ResponseEntity.ok(Map.of(
                "importedCount", imported,
                "message", imported > 0
                        ? "Successfully imported and indexed " + imported + " official Education & Scholarship PDFs."
                        : "Starter knowledge base PDFs are already indexed (duplicates skipped)."
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteDocument(@PathVariable Long id) {
        UserPrincipal admin = SecurityUtils.requireCurrentUser();
        documentService.deleteDocument(id, admin.getId(), admin.getEmail());
        return ResponseEntity.ok(Map.of("message", "Document deleted successfully."));
    }
}
