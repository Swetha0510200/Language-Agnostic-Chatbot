package com.lac.chatbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class ChatDtos {

    private ChatDtos() {}

    public record ChatAskRequest(
            Long conversationId,

            @NotBlank(message = "Question cannot be empty")
            @Size(max = 4000, message = "Question must not exceed 4000 characters")
            String message,

            String preferredLanguage,
            String secondaryLanguage,
            String manualSourceLanguage,
            Boolean simplifyOutput,
            String inputMode,
            String attachmentName,
            @Size(max = 15000, message = "Attached document excerpt too large")
            String attachmentText,
            Boolean useContextMemory
    ) {}

    public record SourceReferenceDto(
            Long documentId,
            String documentTitle,
            String fileName,
            Integer pageNumber,
            String sectionHeading,
            String sourceOrganization,
            String sourceUrl,
            String languageCode,
            Double relevanceScore,
            String excerpt,
            String sourceType
    ) {}

    public record MessageDto(
            Long id,
            Long conversationId,
            String senderType,
            String originalText,
            String detectedLanguage,
            String detectionMethod,
            boolean codeMixed,
            String translatedInputText,
            String responseText,
            String responseLanguage,
            String secondaryResponseText,
            String secondaryResponseLanguage,
            String simplifiedText,
            Double confidenceScore,
            String verificationStatus,
            String uncertaintyWarning,
            String contradictionWarning,
            List<SourceReferenceDto> sources,
            String inputMode,
            Long responseTimeMs,
            Instant createdAt
    ) {}

    public record ConversationDto(
            Long id,
            String title,
            String preferredLanguage,
            String secondaryLanguage,
            Instant createdAt,
            Instant updatedAt,
            int messageCount
    ) {}

    public record ConversationDetailDto(
            Long id,
            String title,
            String preferredLanguage,
            String secondaryLanguage,
            Instant createdAt,
            Instant updatedAt,
            List<MessageDto> messages
    ) {}

    public record UpdateConversationRequest(
            String title,
            String preferredLanguage,
            String secondaryLanguage
    ) {}
}
