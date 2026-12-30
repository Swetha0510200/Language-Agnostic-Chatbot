package com.lac.chatbot.service;

import com.lac.chatbot.dto.AdminDtos.DashboardStatsDto;
import com.lac.chatbot.entity.*;
import com.lac.chatbot.repository.*;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AdminDashboardService {

    private final UserRepository userRepository;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final KnowledgeDocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final FaqEntryRepository faqRepository;
    private final FeedbackRepository feedbackRepository;
    private final SupportRequestRepository supportRepository;
    private final ActivityLogService activityLogService;
    private final SettingsService settingsService;

    public AdminDashboardService(
            UserRepository userRepository,
            ConversationRepository conversationRepository,
            MessageRepository messageRepository,
            KnowledgeDocumentRepository documentRepository,
            DocumentChunkRepository chunkRepository,
            FaqEntryRepository faqRepository,
            FeedbackRepository feedbackRepository,
            SupportRequestRepository supportRepository,
            ActivityLogService activityLogService,
            SettingsService settingsService
    ) {
        this.userRepository = userRepository;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.faqRepository = faqRepository;
        this.feedbackRepository = feedbackRepository;
        this.supportRepository = supportRepository;
        this.activityLogService = activityLogService;
        this.settingsService = settingsService;
    }

    public DashboardStatsDto getStats() {
        Map<String, Long> byLanguage = new LinkedHashMap<>();
        for (Object[] row : messageRepository.countMessagesByDetectedLanguage()) {
            String lang = String.valueOf(row[0]);
            Long cnt = ((Number) row[1]).longValue();
            byLanguage.put(lang, cnt);
        }

        return new DashboardStatsDto(
                userRepository.count(),
                userRepository.countByEnabledTrue(),
                conversationRepository.count(),
                messageRepository.countBySenderType(Message.SenderType.USER),
                documentRepository.countByVerifiedTrueAndStatus(KnowledgeDocument.DocumentStatus.INDEXED),
                chunkRepository.count(),
                faqRepository.count(),
                feedbackRepository.countByRating(Feedback.Rating.HELPFUL),
                feedbackRepository.countByRating(Feedback.Rating.NOT_HELPFUL),
                feedbackRepository.countByReportedIncorrectTrue(),
                supportRepository.countByStatus(SupportRequest.Status.OPEN),
                byLanguage,
                activityLogService.getRecentLogs().stream().limit(15).toList(),
                settingsService.getSystemStatus()
        );
    }
}
