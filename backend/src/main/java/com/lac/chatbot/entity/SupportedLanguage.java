package com.lac.chatbot.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "supported_languages")
public class SupportedLanguage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(name = "native_name", nullable = false, length = 80)
    private String nativeName;

    @Column(name = "bcp47_tag", nullable = false, length = 20)
    private String bcp47Tag;

    @Column(name = "bhashini_code", nullable = false, length = 16)
    private String bhashiniCode;

    @Column(name = "speech_supported", nullable = false)
    private boolean speechSupported = true;

    @Column(name = "tts_supported", nullable = false)
    private boolean ttsSupported = true;

    @Column(nullable = false)
    private boolean active = true;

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
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNativeName() { return nativeName; }
    public void setNativeName(String nativeName) { this.nativeName = nativeName; }
    public String getBcp47Tag() { return bcp47Tag; }
    public void setBcp47Tag(String bcp47Tag) { this.bcp47Tag = bcp47Tag; }
    public String getBhashiniCode() { return bhashiniCode; }
    public void setBhashiniCode(String bhashiniCode) { this.bhashiniCode = bhashiniCode; }
    public boolean isSpeechSupported() { return speechSupported; }
    public void setSpeechSupported(boolean speechSupported) { this.speechSupported = speechSupported; }
    public boolean isTtsSupported() { return ttsSupported; }
    public void setTtsSupported(boolean ttsSupported) { this.ttsSupported = ttsSupported; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
