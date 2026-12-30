package com.lac.chatbot.dto;

import java.time.Instant;

public final class DocumentDtos {

    private DocumentDtos() {}

    public record DocumentDto(
            Long id,
            String title,
            String fileName,
            String fileType,
            String sourceOrganization,
            String sourceUrl,
            String languageCode,
            String category,
            String description,
            boolean verified,
            String status,
            String fileHash,
            String errorMessage,
            int totalPages,
            int totalChunks,
            long fileSizeBytes,
            String uploadedByEmail,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record DocumentChunkDto(
            Long id,
            int chunkIndex,
            int pageNumber,
            String sectionHeading,
            String content,
            String simplifiedContent,
            String languageCode,
            String keywords,
            int tokenCount
    ) {}

    public record UpdateDocumentRequest(
            String title,
            String sourceOrganization,
            String sourceUrl,
            String languageCode,
            String category,
            String description,
            Boolean verified
    ) {}
}
