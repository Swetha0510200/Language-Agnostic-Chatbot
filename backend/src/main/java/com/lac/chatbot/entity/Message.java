package com.lac.chatbot.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "messages")
public class Message {

    public enum SenderType {
        USER, ASSISTANT
    }

    public enum VerificationStatus {
        VERIFIED, PARTIAL, HYBRID, CONVERSATIONAL, EXTERNAL_SOURCE, GENERAL_AI, UNVERIFIED
    }

    public enum InputMode {
        TEXT, VOICE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private Conversation conversation;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_type", nullable = false, length = 20)
    private SenderType senderType;

    @Column(name = "original_text", nullable = false, columnDefinition = "LONGTEXT")
    private String originalText;

    @Column(name = "detected_language", length = 10)
    private String detectedLanguage;

    @Column(name = "detection_method", length = 50)
    private String detectionMethod;

    @Column(name = "code_mixed", nullable = false)
    private boolean codeMixed = false;

    @Column(name = "translated_input_text", columnDefinition = "LONGTEXT")
    private String translatedInputText;

    @Column(name = "response_text", columnDefinition = "LONGTEXT")
    private String responseText;

    @Column(name = "response_language", length = 10)
    private String responseLanguage;

    @Column(name = "secondary_response_text", columnDefinition = "LONGTEXT")
    private String secondaryResponseText;

    @Column(name = "secondary_response_language", length = 10)
    private String secondaryResponseLanguage;

    @Column(name = "simplified_text", columnDefinition = "LONGTEXT")
    private String simplifiedText;

    @Column(name = "confidence_score")
    private Double confidenceScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", length = 20)
    private VerificationStatus verificationStatus;

    @Column(name = "uncertainty_warning", columnDefinition = "TEXT")
    private String uncertaintyWarning;

    @Column(name = "contradiction_warning", columnDefinition = "TEXT")
    private String contradictionWarning;

    @Column(name = "sources_json", columnDefinition = "LONGTEXT")
    private String sourcesJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "input_mode", nullable = false, length = 20)
    private InputMode inputMode = InputMode.TEXT;

    @Column(name = "response_time_ms")
    private Long responseTimeMs;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Conversation getConversation() { return conversation; }
    public void setConversation(Conversation conversation) { this.conversation = conversation; }
    public SenderType getSenderType() { return senderType; }
    public void setSenderType(SenderType senderType) { this.senderType = senderType; }
    public String getOriginalText() { return originalText; }
    public void setOriginalText(String originalText) { this.originalText = originalText; }
    public String getDetectedLanguage() { return detectedLanguage; }
    public void setDetectedLanguage(String detectedLanguage) { this.detectedLanguage = detectedLanguage; }
    public String getDetectionMethod() { return detectionMethod; }
    public void setDetectionMethod(String detectionMethod) { this.detectionMethod = detectionMethod; }
    public boolean isCodeMixed() { return codeMixed; }
    public void setCodeMixed(boolean codeMixed) { this.codeMixed = codeMixed; }
    public String getTranslatedInputText() { return translatedInputText; }
    public void setTranslatedInputText(String translatedInputText) { this.translatedInputText = translatedInputText; }
    public String getResponseText() { return responseText; }
    public void setResponseText(String responseText) { this.responseText = responseText; }
    public String getResponseLanguage() { return responseLanguage; }
    public void setResponseLanguage(String responseLanguage) { this.responseLanguage = responseLanguage; }
    public String getSecondaryResponseText() { return secondaryResponseText; }
    public void setSecondaryResponseText(String secondaryResponseText) { this.secondaryResponseText = secondaryResponseText; }
    public String getSecondaryResponseLanguage() { return secondaryResponseLanguage; }
    public void setSecondaryResponseLanguage(String secondaryResponseLanguage) { this.secondaryResponseLanguage = secondaryResponseLanguage; }
    public String getSimplifiedText() { return simplifiedText; }
    public void setSimplifiedText(String simplifiedText) { this.simplifiedText = simplifiedText; }
    public Double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Double confidenceScore) { this.confidenceScore = confidenceScore; }
    public VerificationStatus getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(VerificationStatus verificationStatus) { this.verificationStatus = verificationStatus; }
    public String getUncertaintyWarning() { return uncertaintyWarning; }
    public void setUncertaintyWarning(String uncertaintyWarning) { this.uncertaintyWarning = uncertaintyWarning; }
    public String getContradictionWarning() { return contradictionWarning; }
    public void setContradictionWarning(String contradictionWarning) { this.contradictionWarning = contradictionWarning; }
    public String getSourcesJson() { return sourcesJson; }
    public void setSourcesJson(String sourcesJson) { this.sourcesJson = sourcesJson; }
    public InputMode getInputMode() { return inputMode; }
    public void setInputMode(InputMode inputMode) { this.inputMode = inputMode; }
    public Long getResponseTimeMs() { return responseTimeMs; }
    public void setResponseTimeMs(Long responseTimeMs) { this.responseTimeMs = responseTimeMs; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
