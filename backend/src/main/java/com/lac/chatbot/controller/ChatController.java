package com.lac.chatbot.controller;

import com.lac.chatbot.dto.ChatDtos.*;
import com.lac.chatbot.entity.SupportedLanguage;
import com.lac.chatbot.exception.BadRequestException;
import com.lac.chatbot.security.SecurityUtils;
import com.lac.chatbot.security.UserPrincipal;
import com.lac.chatbot.service.ChatService;
import com.lac.chatbot.service.DocumentProcessingService;
import com.lac.chatbot.service.LanguageService;
import com.lac.chatbot.service.LlmAnswerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final DocumentProcessingService documentProcessingService;
    private final LlmAnswerService llmAnswerService;
    private final LanguageService languageService;

    public ChatController(
            ChatService chatService,
            DocumentProcessingService documentProcessingService,
            LlmAnswerService llmAnswerService,
            LanguageService languageService
    ) {
        this.chatService = chatService;
        this.documentProcessingService = documentProcessingService;
        this.llmAnswerService = llmAnswerService;
        this.languageService = languageService;
    }

    @PostMapping("/ask")
    public ResponseEntity<MessageDto> ask(@Valid @RequestBody ChatAskRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(chatService.askQuestion(principal.getId(), request));
    }

    @PostMapping(value = "/ask/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter askStream(@Valid @RequestBody ChatAskRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        SseEmitter emitter = new SseEmitter(320_000L);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        emitter.onCompletion(() -> cancelled.set(true));
        emitter.onTimeout(() -> {
            cancelled.set(true);
            emitter.complete();
        });
        emitter.onError(ex -> cancelled.set(true));
        Thread.ofVirtual().start(() -> chatService.streamQuestion(principal.getId(), request, emitter, cancelled));
        return emitter;
    }

    @GetMapping("/conversations")
    public ResponseEntity<List<ConversationDto>> listConversations(@RequestParam(required = false) String q) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(chatService.listConversations(principal.getId(), q));
    }

    @PostMapping("/conversations")
    public ResponseEntity<ConversationDto> createConversation(@RequestBody(required = false) Map<String, String> body) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        String title = body != null ? body.get("title") : null;
        String prefLang = body != null ? body.get("preferredLanguage") : null;
        String secLang = body != null ? body.get("secondaryLanguage") : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(chatService.createConversation(principal.getId(), title, prefLang, secLang));
    }

    @GetMapping("/conversations/{id}")
    public ResponseEntity<ConversationDetailDto> getConversation(@PathVariable Long id) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(chatService.getConversationDetail(id, principal.getId()));
    }

    @PutMapping("/conversations/{id}")
    public ResponseEntity<ConversationDto> updateConversation(
            @PathVariable Long id,
            @RequestBody UpdateConversationRequest request
    ) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(chatService.updateConversation(id, principal.getId(), request));
    }

    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<Map<String, String>> deleteConversation(@PathVariable Long id) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        chatService.deleteConversation(id, principal.getId(), principal.getEmail());
        return ResponseEntity.ok(Map.of("message", "Conversation deleted successfully."));
    }

    @PostMapping(value = "/extract-attachment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentProcessingService.AttachmentExtractResult> extractAttachment(
            @RequestParam("file") MultipartFile file
    ) {
        SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(documentProcessingService.extractTransientAttachment(file));
    }

    @PostMapping(value = "/analyze-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<LlmAnswerService.ImageAnalysisResult> analyzeImage(
            @RequestParam("image") MultipartFile image,
            @RequestParam(value = "prompt", required = false) String prompt,
            @RequestParam(value = "preferredLanguage", required = false, defaultValue = "en") String preferredLanguage
    ) {
        SecurityUtils.requireCurrentUser();
        if (image == null || image.isEmpty()) {
            throw new BadRequestException("Please select an image file.");
        }
        if (image.getSize() > 5L * 1024L * 1024L) {
            throw new BadRequestException("Image size must not exceed 5 MB.");
        }
        SupportedLanguage lang = languageService.getByCodeOrDefault(preferredLanguage);
        try {
            return ResponseEntity.ok(llmAnswerService.analyzeImage(
                    image.getBytes(), image.getContentType(), prompt, lang.getCode(), lang.getName()));
        } catch (IOException ex) {
            throw new BadRequestException("Could not read image bytes: " + ex.getMessage());
        }
    }

    @GetMapping("/conversations/{id}/export")
    public ResponseEntity<byte[]> exportConversation(@PathVariable Long id) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        String md = chatService.exportConversationAsMarkdown(id, principal.getId());
        byte[] bytes = md.getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=conversation-" + id + ".md")
                .contentType(MediaType.TEXT_MARKDOWN)
                .body(bytes);
    }
}
