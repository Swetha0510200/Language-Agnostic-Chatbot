package com.lac.chatbot.service;

import com.lac.chatbot.dto.AdminDtos.FaqDto;
import com.lac.chatbot.dto.AdminDtos.FaqRequest;
import com.lac.chatbot.entity.FaqEntry;
import com.lac.chatbot.entity.User;
import com.lac.chatbot.exception.ResourceNotFoundException;
import com.lac.chatbot.repository.FaqEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class FaqService {

    private final FaqEntryRepository faqRepository;
    private final UserService userService;
    private final ActivityLogService activityLogService;
    private final QueryCacheService queryCacheService;

    public FaqService(
            FaqEntryRepository faqRepository,
            UserService userService,
            ActivityLogService activityLogService,
            QueryCacheService queryCacheService
    ) {
        this.faqRepository = faqRepository;
        this.userService = userService;
        this.activityLogService = activityLogService;
        this.queryCacheService = queryCacheService;
    }

    public List<FaqDto> getPublicFaqs() {
        return faqRepository.findByActiveTrueAndVerifiedTrueOrderByUpdatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    public List<FaqDto> getAllFaqs() {
        return faqRepository.findAllByOrderByUpdatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public FaqDto createFaq(FaqRequest req, Long adminId, String adminEmail) {
        User admin = userService.getUserEntity(adminId);
        FaqEntry faq = new FaqEntry();
        applyFields(faq, req);
        faq.setCreatedBy(admin);
        FaqEntry saved = faqRepository.save(faq);
        queryCacheService.invalidateAll();
        activityLogService.log(adminId, adminEmail, "FAQ_CREATE", "FAQ", saved.getId(),
                "Created FAQ in " + saved.getLanguageCode(), "SUCCESS");
        return toDto(saved);
    }

    @Transactional
    public FaqDto updateFaq(Long id, FaqRequest req, Long adminId, String adminEmail) {
        FaqEntry faq = faqRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FAQ entry not found: " + id));
        applyFields(faq, req);
        FaqEntry saved = faqRepository.save(faq);
        queryCacheService.invalidateAll();
        activityLogService.log(adminId, adminEmail, "FAQ_UPDATE", "FAQ", saved.getId(),
                "Updated FAQ #" + saved.getId(), "SUCCESS");
        return toDto(saved);
    }

    @Transactional
    public void deleteFaq(Long id, Long adminId, String adminEmail) {
        FaqEntry faq = faqRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FAQ entry not found: " + id));
        faqRepository.delete(faq);
        queryCacheService.invalidateAll();
        activityLogService.log(adminId, adminEmail, "FAQ_DELETE", "FAQ", id,
                "Deleted FAQ #" + id, "SUCCESS");
    }

    private void applyFields(FaqEntry faq, FaqRequest req) {
        faq.setQuestion(req.question().trim());
        faq.setAnswer(req.answer().trim());
        faq.setLanguageCode(req.languageCode().trim().toLowerCase(Locale.ROOT));
        faq.setSourceName(req.sourceName() != null && !req.sourceName().isBlank() ? req.sourceName().trim() : null);
        faq.setSourceUrl(req.sourceUrl() != null && !req.sourceUrl().isBlank() ? req.sourceUrl().trim() : null);
        faq.setCategory(req.category() != null && !req.category().isBlank() ? req.category().trim() : "General");
        faq.setVerified(req.verified() == null || req.verified());
        faq.setActive(req.active() == null || req.active());
    }

    private FaqDto toDto(FaqEntry f) {
        return new FaqDto(
                f.getId(),
                f.getQuestion(),
                f.getAnswer(),
                f.getLanguageCode(),
                f.getSourceName(),
                f.getSourceUrl(),
                f.getCategory(),
                f.isVerified(),
                f.isActive(),
                f.getCreatedAt(),
                f.getUpdatedAt()
        );
    }
}
