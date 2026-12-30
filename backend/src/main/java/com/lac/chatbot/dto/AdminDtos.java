package com.lac.chatbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class AdminDtos {

    private AdminDtos() {}

    public record LanguageDto(
            Long id,
            String code,
            String name,
            String nativeName,
            String bcp47Tag,
            String bhashiniCode,
            boolean speechSupported,
            boolean ttsSupported,
            boolean active
    ) {}

    public record CreateLanguageRequest(
            @NotBlank String code,
            @NotBlank String name,
            @NotBlank String nativeName,
            @NotBlank String bcp47Tag,
            @NotBlank String bhashiniCode,
            boolean speechSupported,
            boolean ttsSupported,
            boolean active
    ) {}

    public record UpdateLanguageRequest(
            String name,
            String nativeName,
            String bcp47Tag,
            String bhashiniCode,
            Boolean speechSupported,
            Boolean ttsSupported,
            Boolean active
    ) {}

    public record FaqDto(
            Long id,
            String question,
            String answer,
            String languageCode,
            String sourceName,
            String sourceUrl,
            String category,
            boolean verified,
            boolean active,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record FaqRequest(
            @NotBlank(message = "Question is required") String question,
            @NotBlank(message = "Answer is required") String answer,
            @NotBlank(message = "Language code is required") String languageCode,
            String sourceName,
            String sourceUrl,
            String category,
            Boolean verified,
            Boolean active
    ) {}

    public record FeedbackCreateRequest(
            @NotNull(message = "Message ID is required") Long messageId,
            @NotBlank(message = "Rating is required (HELPFUL or NOT_HELPFUL)") String rating,
            boolean reportedIncorrect,
            String comment
    ) {}

    public record FeedbackUpdateRequest(
            @NotBlank String adminStatus,
            String adminNotes
    ) {}

    public record FeedbackDto(
            Long id,
            Long messageId,
            Long conversationId,
            String userEmail,
            String userQuestion,
            String botResponse,
            String rating,
            boolean reportedIncorrect,
            String comment,
            String adminStatus,
            String adminNotes,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record SupportCreateRequest(
            Long conversationId,
            Long messageId,
            @NotBlank(message = "Subject is required") String subject,
            @NotBlank(message = "Description is required") String description,
            String preferredLanguage
    ) {}

    public record SupportUpdateRequest(
            @NotBlank String status,
            String adminResponse
    ) {}

    public record SupportRequestDto(
            Long id,
            Long userId,
            String userEmail,
            String userFullName,
            Long conversationId,
            Long messageId,
            String subject,
            String description,
            String preferredLanguage,
            String status,
            String adminResponse,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record ActivityLogDto(
            Long id,
            Long userId,
            String userEmail,
            String action,
            String entityType,
            Long entityId,
            String details,
            String ipAddress,
            String status,
            Instant createdAt
    ) {}

    public record SettingDto(
            String key,
            String value,
            String description,
            Instant updatedAt
    ) {}

    public record UpdateSettingsRequest(
            @NotNull Map<String, String> settings
    ) {}

    public record DashboardStatsDto(
            long totalUsers,
            long activeUsers,
            long totalConversations,
            long totalUserMessages,
            long totalVerifiedDocuments,
            long totalDocumentChunks,
            long totalFaqs,
            long helpfulFeedbackCount,
            long notHelpfulFeedbackCount,
            long reportedIncorrectCount,
            long openSupportRequests,
            Map<String, Long> messagesByLanguage,
            List<ActivityLogDto> recentLogs,
            SystemStatusDto systemStatus
    ) {}

    public record SystemStatusDto(
            boolean bhashiniConfigured,
            boolean llmConfigured,
            String llmProvider,
            String llmModel,
            boolean webSearchConfigured,
            String webSearchProvider,
            boolean visionConfigured,
            String visionModel,
            boolean allowUserDocumentUpload,
            String message
    ) {}
}
