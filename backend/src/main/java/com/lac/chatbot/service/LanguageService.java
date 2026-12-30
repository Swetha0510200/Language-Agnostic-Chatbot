package com.lac.chatbot.service;

import com.lac.chatbot.dto.AdminDtos.CreateLanguageRequest;
import com.lac.chatbot.dto.AdminDtos.LanguageDto;
import com.lac.chatbot.dto.AdminDtos.UpdateLanguageRequest;
import com.lac.chatbot.entity.SupportedLanguage;
import com.lac.chatbot.exception.BadRequestException;
import com.lac.chatbot.exception.ResourceNotFoundException;
import com.lac.chatbot.repository.SupportedLanguageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LanguageService {

    private final SupportedLanguageRepository languageRepository;

    public LanguageService(SupportedLanguageRepository languageRepository) {
        this.languageRepository = languageRepository;
    }

    public List<LanguageDto> getActiveLanguages() {
        return languageRepository.findByActiveTrueOrderByIdAsc().stream()
                .map(this::toDto)
                .toList();
    }

    public List<LanguageDto> getAllLanguages() {
        return languageRepository.findAllByOrderByIdAsc().stream()
                .map(this::toDto)
                .toList();
    }

    public SupportedLanguage getByCodeOrDefault(String code) {
        if (code == null || code.isBlank()) {
            return languageRepository.findByCodeIgnoreCase("en").orElseThrow();
        }
        return languageRepository.findByCodeIgnoreCase(code.trim())
                .orElseGet(() -> languageRepository.findByCodeIgnoreCase("en").orElseThrow());
    }

    @Transactional
    public LanguageDto createLanguage(CreateLanguageRequest req) {
        String code = req.code().trim().toLowerCase();
        if (languageRepository.findByCodeIgnoreCase(code).isPresent()) {
            throw new BadRequestException("Language with code '" + code + "' already exists.");
        }
        SupportedLanguage lang = new SupportedLanguage();
        lang.setCode(code);
        lang.setName(req.name().trim());
        lang.setNativeName(req.nativeName().trim());
        lang.setBcp47Tag(req.bcp47Tag().trim());
        lang.setBhashiniCode(req.bhashiniCode().trim());
        lang.setSpeechSupported(req.speechSupported());
        lang.setTtsSupported(req.ttsSupported());
        lang.setActive(req.active());
        return toDto(languageRepository.save(lang));
    }

    @Transactional
    public LanguageDto updateLanguage(Long id, UpdateLanguageRequest req) {
        SupportedLanguage lang = languageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Language not found: " + id));
        if (req.name() != null && !req.name().isBlank()) lang.setName(req.name().trim());
        if (req.nativeName() != null && !req.nativeName().isBlank()) lang.setNativeName(req.nativeName().trim());
        if (req.bcp47Tag() != null && !req.bcp47Tag().isBlank()) lang.setBcp47Tag(req.bcp47Tag().trim());
        if (req.bhashiniCode() != null && !req.bhashiniCode().isBlank()) lang.setBhashiniCode(req.bhashiniCode().trim());
        if (req.speechSupported() != null) lang.setSpeechSupported(req.speechSupported());
        if (req.ttsSupported() != null) lang.setTtsSupported(req.ttsSupported());
        if (req.active() != null) lang.setActive(req.active());
        return toDto(languageRepository.save(lang));
    }

    public LanguageDto toDto(SupportedLanguage l) {
        return new LanguageDto(
                l.getId(),
                l.getCode(),
                l.getName(),
                l.getNativeName(),
                l.getBcp47Tag(),
                l.getBhashiniCode(),
                l.isSpeechSupported(),
                l.isTtsSupported(),
                l.isActive()
        );
    }
}
