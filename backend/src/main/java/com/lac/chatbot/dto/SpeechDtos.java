package com.lac.chatbot.dto;

import jakarta.validation.constraints.NotBlank;

public final class SpeechDtos {

    private SpeechDtos() {}

    public record TranscribeRequest(
            @NotBlank(message = "Audio base64 data is required")
            String audioBase64,
            @NotBlank(message = "Language code is required")
            String languageCode,
            String audioFormat
    ) {}

    public record TranscribeResponse(
            boolean externalServiceUsed,
            String serviceName,
            String transcript,
            String languageCode,
            String message
    ) {}

    public record SynthesizeRequest(
            @NotBlank(message = "Text is required")
            String text,
            @NotBlank(message = "Language code is required")
            String languageCode,
            String gender
    ) {}

    public record SynthesizeResponse(
            boolean externalServiceUsed,
            String serviceName,
            String audioBase64,
            String mimeType,
            String languageCode,
            String message
    ) {}
}
