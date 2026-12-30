package com.lac.chatbot.service;

import com.lac.chatbot.config.AppProperties;
import com.lac.chatbot.dto.AdminDtos.SettingDto;
import com.lac.chatbot.dto.AdminDtos.SystemStatusDto;
import com.lac.chatbot.entity.ChatbotSetting;
import com.lac.chatbot.repository.ChatbotSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class SettingsService {

    private final ChatbotSettingRepository settingRepository;
    private final AppProperties appProperties;

    public SettingsService(ChatbotSettingRepository settingRepository, AppProperties appProperties) {
        this.settingRepository = settingRepository;
        this.appProperties = appProperties;
    }

    public List<SettingDto> getAllSettings() {
        return settingRepository.findAll().stream()
                .map(s -> new SettingDto(s.getSettingKey(), s.getSettingValue(), s.getDescription(), s.getUpdatedAt()))
                .toList();
    }

    @Transactional
    public List<SettingDto> updateSettings(Map<String, String> updates) {
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            ChatbotSetting setting = settingRepository.findBySettingKey(entry.getKey())
                    .orElseGet(() -> new ChatbotSetting(entry.getKey(), entry.getValue(), "Custom setting"));
            setting.setSettingValue(entry.getValue() != null ? entry.getValue().trim() : "");
            settingRepository.save(setting);
        }
        return getAllSettings();
    }

    public String getString(String key, String fallback) {
        return settingRepository.findBySettingKey(key)
                .map(ChatbotSetting::getSettingValue)
                .orElse(fallback);
    }

    public double getDouble(String key, double fallback) {
        try {
            return Double.parseDouble(getString(key, String.valueOf(fallback)));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public int getInt(String key, int fallback) {
        try {
            return Integer.parseInt(getString(key, String.valueOf(fallback)));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public boolean getBoolean(String key, boolean fallback) {
        return Boolean.parseBoolean(getString(key, String.valueOf(fallback)));
    }

    public SystemStatusDto getSystemStatus() {
        boolean bhashini = appProperties.getBhashini().isConfigured();
        boolean llm = appProperties.getLlm().isConfigured();
        boolean liveSearch = appProperties.getSearch().isLiveSearchConfigured();
        boolean externalSources = getBoolean("enable_external_public_sources", true);
        String visionModel = appProperties.getLlm().getVisionModel() != null
                ? appProperties.getLlm().getVisionModel().trim() : "";
        boolean visionConfigured = "ollama".equalsIgnoreCase(appProperties.getLlm().getProvider()) && !visionModel.isBlank();

        StringBuilder msg = new StringBuilder();
        if (llm) {
            msg.append("AI Provider (").append(appProperties.getLlm().getProvider())
                    .append(" / ").append(appProperties.getLlm().getModel()).append(") active. ");
        } else {
            msg.append("External/Local LLM disabled (Verified PDF RAG active). ");
        }
        if (liveSearch) {
            msg.append("Live Web Search (").append(appProperties.getSearch().getProvider()).append(") active. ");
        } else if (externalSources) {
            msg.append("Live Web Search API key not configured (encyclopedic Wikipedia fallback only; set SEARCH_PROVIDER & SEARCH_API_KEY for real-time search). ");
        }
        if (!bhashini) {
            msg.append("BHASHINI credentials not set (built-in language detection & browser speech active).");
        } else {
            msg.append("BHASHINI NMT/ASR/TTS configured.");
        }

        return new SystemStatusDto(
                bhashini,
                llm,
                appProperties.getLlm().getProvider(),
                appProperties.getLlm().getModel(),
                liveSearch,
                appProperties.getSearch().getProvider(),
                visionConfigured,
                visionModel,
                false,
                msg.toString().trim()
        );
    }
}
