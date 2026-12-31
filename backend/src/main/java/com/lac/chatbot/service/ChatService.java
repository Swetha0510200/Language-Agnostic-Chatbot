package com.lac.chatbot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lac.chatbot.dto.ChatDtos.*;
import com.lac.chatbot.entity.Conversation;
import com.lac.chatbot.entity.Message;
import com.lac.chatbot.entity.SupportedLanguage;
import com.lac.chatbot.entity.User;
import com.lac.chatbot.exception.ResourceNotFoundException;
import com.lac.chatbot.repository.ConversationRepository;
import com.lac.chatbot.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class ChatService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final UserService userService;
    private final LanguageService languageService;
    private final LanguageDetectionService detectionService;
    private final MixedLanguageService mixedLanguageService;
    private final GreetingService greetingService;
    private final KnowledgeRouterService knowledgeRouterService;
    private final TranslationService translationService;
    private final RetrievalService retrievalService;
    private final ContradictionDetectorService contradictionDetectorService;
    private final LlmAnswerService llmAnswerService;
    private final WebSearchService webSearchService;
    private final SettingsService settingsService;
    private final ActivityLogService activityLogService;
    private final MathEvaluationService mathEvaluationService;
    private final DocumentProcessingService documentProcessingService;
    private final ObjectMapper objectMapper;

    public ChatService(
            ConversationRepository conversationRepository,
            MessageRepository messageRepository,
            UserService userService,
            LanguageService languageService,
            LanguageDetectionService detectionService,
            MixedLanguageService mixedLanguageService,
            GreetingService greetingService,
            KnowledgeRouterService knowledgeRouterService,
            TranslationService translationService,
            RetrievalService retrievalService,
            ContradictionDetectorService contradictionDetectorService,
            LlmAnswerService llmAnswerService,
            WebSearchService webSearchService,
            SettingsService settingsService,
            ActivityLogService activityLogService,
            MathEvaluationService mathEvaluationService,
            DocumentProcessingService documentProcessingService,
            ObjectMapper objectMapper
    ) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userService = userService;
        this.languageService = languageService;
        this.detectionService = detectionService;
        this.mixedLanguageService = mixedLanguageService;
        this.greetingService = greetingService;
        this.knowledgeRouterService = knowledgeRouterService;
        this.translationService = translationService;
        this.retrievalService = retrievalService;
        this.contradictionDetectorService = contradictionDetectorService;
        this.llmAnswerService = llmAnswerService;
        this.webSearchService = webSearchService;
        this.settingsService = settingsService;
        this.activityLogService = activityLogService;
        this.mathEvaluationService = mathEvaluationService;
        this.documentProcessingService = documentProcessingService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<ConversationDto> listConversations(Long userId, String search) {
        List<Conversation> list = (search != null && !search.isBlank())
                ? conversationRepository.searchByUserAndTitle(userId, search.trim())
                : conversationRepository.findByUserIdAndArchivedFalseOrderByUpdatedAtDesc(userId);
        return list.stream().map(this::toConversationDto).toList();
    }

    @Transactional(readOnly = true)
    public ConversationDetailDto getConversationDetail(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found."));
        List<MessageDto> messages = messageRepository.findByConversationIdOrderByCreatedAtAsc(conv.getId())
                .stream()
                .map(this::toMessageDto)
                .toList();
        return new ConversationDetailDto(
                conv.getId(),
                conv.getTitle(),
                conv.getPreferredLanguage(),
                conv.getSecondaryLanguage(),
                conv.getCreatedAt(),
                conv.getUpdatedAt(),
                messages
        );
    }

    @Transactional
    public ConversationDto createConversation(Long userId, String title, String preferredLanguage, String secondaryLanguage) {
        User user = userService.getUserEntity(userId);
        Conversation conv = new Conversation();
        conv.setUser(user);
        conv.setTitle(title != null && !title.isBlank() ? truncate(title.trim(), 120) : "New Multilingual Chat");
        conv.setPreferredLanguage(preferredLanguage != null && !preferredLanguage.isBlank()
                ? preferredLanguage.trim().toLowerCase(Locale.ROOT)
                : user.getPreferredLanguageCode());
        conv.setSecondaryLanguage(secondaryLanguage != null && !secondaryLanguage.isBlank()
                ? secondaryLanguage.trim().toLowerCase(Locale.ROOT)
                : user.getSecondaryLanguageCode());
        return toConversationDto(conversationRepository.save(conv));
    }

    @Transactional
    public ConversationDto updateConversation(Long conversationId, Long userId, UpdateConversationRequest req) {
        Conversation conv = conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found."));
        if (req.title() != null && !req.title().isBlank()) conv.setTitle(truncate(req.title().trim(), 120));
        if (req.preferredLanguage() != null && !req.preferredLanguage().isBlank()) {
            conv.setPreferredLanguage(req.preferredLanguage().trim().toLowerCase(Locale.ROOT));
        }
        if (req.secondaryLanguage() != null) {
            conv.setSecondaryLanguage(req.secondaryLanguage().isBlank() ? null : req.secondaryLanguage().trim().toLowerCase(Locale.ROOT));
        }
        return toConversationDto(conversationRepository.save(conv));
    }

    @Transactional
    public void deleteConversation(Long conversationId, Long userId, String userEmail) {
        Conversation conv = conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found."));
        conversationRepository.delete(conv);
        activityLogService.log(userId, userEmail, "CONVERSATION_DELETE", "CONVERSATION", conversationId,
                "Deleted conversation '" + conv.getTitle() + "'", "SUCCESS");
    }

    @Transactional
    public int deleteAllUserConversations(Long userId, String userEmail) {
        List<Conversation> all = conversationRepository.findByUserIdAndArchivedFalseOrderByUpdatedAtDesc(userId);
        int count = all.size();
        conversationRepository.deleteAll(all);
        activityLogService.log(userId, userEmail, "CONVERSATION_CLEAR_ALL", "USER", userId,
                "Cleared " + count + " private conversation(s)", "SUCCESS");
        return count;
    }

    @Transactional(readOnly = true)
    public String exportConversationAsMarkdown(Long conversationId, Long userId) {
        ConversationDetailDto detail = getConversationDetail(conversationId, userId);
        StringBuilder md = new StringBuilder();
        md.append("# ").append(detail.title()).append("\n\n");
        md.append("- Preferred Language: ").append(detail.preferredLanguage()).append("\n");
        if (detail.secondaryLanguage() != null) {
            md.append("- Comparison Language: ").append(detail.secondaryLanguage()).append("\n");
        }
        md.append("- Exported At: ").append(java.time.Instant.now()).append("\n\n---\n\n");

        for (MessageDto m : detail.messages()) {
            if ("USER".equals(m.senderType())) {
                md.append("### User (").append(m.detectedLanguage()).append(m.codeMixed() ? ", code-mixed" : "").append(")\n");
                md.append(m.originalText()).append("\n\n");
            } else {
                md.append("### Assistant [").append(m.verificationStatus())
                        .append(" | Confidence: ").append(m.confidenceScore() != null ? Math.round(m.confidenceScore() * 100) + "%" : "N/A")
                        .append("]\n");
                md.append(m.responseText() != null ? m.responseText() : m.originalText()).append("\n\n");
                if (m.secondaryResponseText() != null && !m.secondaryResponseText().isBlank()) {
                    md.append("**Comparison (").append(m.secondaryResponseLanguage()).append("):**\n");
                    md.append(m.secondaryResponseText()).append("\n\n");
                }
                if (m.sources() != null && !m.sources().isEmpty()) {
                    md.append("**Sources:**\n");
                    for (SourceReferenceDto s : m.sources()) {
                        md.append("- ").append(s.documentTitle()).append(" (").append(s.fileName())
                                .append(", Page ").append(s.pageNumber()).append(")\n");
                    }
                    md.append("\n");
                }
                md.append("---\n\n");
            }
        }
        return md.toString();
    }

    @Transactional
    public MessageDto askQuestion(Long userId, ChatAskRequest request) {
        long startMs = System.currentTimeMillis();
        User user = userService.getUserEntity(userId);
        String rawQuestion = request.message().trim();

        Conversation conversation;
        if (request.conversationId() != null) {
            conversation = conversationRepository.findByIdAndUserId(request.conversationId(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Conversation not found."));
        } else {
            conversation = new Conversation();
            conversation.setUser(user);
            conversation.setTitle(truncate(rawQuestion, 75));
            conversation.setPreferredLanguage(user.getPreferredLanguageCode());
            conversation.setSecondaryLanguage(user.getSecondaryLanguageCode());
            conversation = conversationRepository.save(conversation);
        }

        String targetLang = (request.preferredLanguage() != null && !request.preferredLanguage().isBlank())
                ? request.preferredLanguage().trim().toLowerCase(Locale.ROOT)
                : conversation.getPreferredLanguage();
        String secondaryLang = (request.secondaryLanguage() != null)
                ? (request.secondaryLanguage().isBlank() ? null : request.secondaryLanguage().trim().toLowerCase(Locale.ROOT))
                : conversation.getSecondaryLanguage();

        conversation.setPreferredLanguage(targetLang);
        conversation.setSecondaryLanguage(secondaryLang);

        LanguageDetectionService.DetectionResult detected = detectionService.detect(rawQuestion, request.manualSourceLanguage());
        String expandedQuery = mixedLanguageService.expandForSearch(rawQuestion);
        TranslationService.TranslationOutcome queryTranslation = !"en".equalsIgnoreCase(detected.languageCode())
                ? translationService.translate(rawQuestion, detected.languageCode(), "en")
                : new TranslationService.TranslationOutcome(rawQuestion, false, false, null);

        String translatedQueryText = queryTranslation.translated() ? queryTranslation.text() : expandedQuery;

        boolean memoryAllowed = (request.useContextMemory() != null)
                ? Boolean.TRUE.equals(request.useContextMemory())
                : user.isContextMemoryEnabledEffective();

        int maxContext = memoryAllowed ? settingsService.getInt("max_context_messages", 6) : 0;
        List<Message> existingMessages = maxContext > 0
                ? messageRepository.findByConversationIdOrderByCreatedAtAsc(conversation.getId())
                : List.of();
        List<LlmAnswerService.ChatTurn> historyTurns = new ArrayList<>();
        List<String> recentUserTexts = new ArrayList<>();
        StringBuilder contextQueryBuilder = new StringBuilder(translatedQueryText);

        int startIdx = Math.max(0, existingMessages.size() - maxContext);
        List<Message> recentSlice = existingMessages.subList(startIdx, existingMessages.size());
        boolean looksLikeFollowUp = memoryAllowed && isFollowUpQuestion(rawQuestion);

        for (Message prev : recentSlice) {
            if (prev.getSenderType() == Message.SenderType.USER) {
                recentUserTexts.add(prev.getOriginalText());
                historyTurns.add(new LlmAnswerService.ChatTurn("USER", prev.getOriginalText()));
                if (looksLikeFollowUp) {
                    contextQueryBuilder.append(" ").append(
                            prev.getTranslatedInputText() != null ? prev.getTranslatedInputText() : prev.getOriginalText()
                    );
                }
            } else if (prev.getResponseText() != null) {
                historyTurns.add(new LlmAnswerService.ChatTurn("ASSISTANT", truncate(prev.getResponseText(), 450)));
            }
        }

        Message userMessage = new Message();
        userMessage.setConversation(conversation);
        userMessage.setSenderType(Message.SenderType.USER);
        userMessage.setOriginalText(rawQuestion);
        userMessage.setDetectedLanguage(detected.languageCode());
        userMessage.setDetectionMethod(detected.detectionMethod());
        userMessage.setCodeMixed(detected.codeMixed());
        userMessage.setTranslatedInputText(translatedQueryText);
        userMessage.setInputMode("VOICE".equalsIgnoreCase(request.inputMode()) ? Message.InputMode.VOICE : Message.InputMode.TEXT);
        messageRepository.save(userMessage);

        Message assistantMessage = new Message();
        assistantMessage.setConversation(conversation);
        assistantMessage.setSenderType(Message.SenderType.ASSISTANT);
        assistantMessage.setDetectedLanguage(detected.languageCode());
        assistantMessage.setDetectionMethod(detected.detectionMethod());
        assistantMessage.setCodeMixed(detected.codeMixed());
        assistantMessage.setTranslatedInputText(translatedQueryText);
        assistantMessage.setResponseLanguage(targetLang);
        assistantMessage.setInputMode(userMessage.getInputMode());

        SupportedLanguage targetLangEntity = languageService.getByCodeOrDefault(targetLang);
        String routeLabel = "USER_ATTACHMENT";

        if (request.attachmentText() != null && !request.attachmentText().isBlank()) {
            handleUserAttachmentQuestion(
                    assistantMessage, rawQuestion,
                    request.attachmentName() != null ? request.attachmentName() : "Uploaded File",
                    request.attachmentText(),
                    targetLang, targetLangEntity.getName(), historyTurns
            );
        } else {
            KnowledgeRouterService.KnowledgeRoute route = knowledgeRouterService.decideRoute(
                    rawQuestion, expandedQuery, recentUserTexts);
            routeLabel = route.name();

            switch (route) {
                case GREETING -> handleGreeting(assistantMessage, rawQuestion, targetLang);
                case DOCUMENT_RAG -> handleDocumentRag(
                        assistantMessage, rawQuestion, contextQueryBuilder.toString(),
                        targetLang, targetLangEntity.getName(), secondaryLang,
                        historyTurns, Boolean.TRUE.equals(request.simplifyOutput())
                );
                case WEB_SEARCH -> handleWebSearch(
                        assistantMessage, rawQuestion, translatedQueryText, detected.languageCode(),
                        targetLang, targetLangEntity.getName(), historyTurns,
                        Boolean.TRUE.equals(request.simplifyOutput())
                );
                case HYBRID_MULTI_SOURCE -> handleHybridMultiSource(
                        assistantMessage, rawQuestion, contextQueryBuilder.toString(), detected.languageCode(),
                        targetLang, targetLangEntity.getName(), historyTurns,
                        Boolean.TRUE.equals(request.simplifyOutput())
                );
                case GENERAL_AI -> handleGeneralAi(
                        assistantMessage, rawQuestion, targetLang, targetLangEntity.getName(), historyTurns
                );
            }
        }

        if (existingMessages.isEmpty()) {
            conversation.setTitle(truncate(rawQuestion, 75));
        }
        conversationRepository.save(conversation);

        long elapsedMs = System.currentTimeMillis() - startMs;
        assistantMessage.setResponseTimeMs(elapsedMs);
        Message savedAssistant = messageRepository.save(assistantMessage);

        activityLogService.log(userId, user.getEmail(), "CHAT_QUERY", "CONVERSATION", conversation.getId(),
                "Route=" + routeLabel + ", Detected=" + detected.languageCode() + ", Target=" + targetLang
                        + ", Status=" + savedAssistant.getVerificationStatus() + ", TimeMs=" + elapsedMs,
                "SUCCESS");

        return toMessageDto(savedAssistant);
    }

    private void handleGreeting(Message assistantMessage, String rawQuestion, String targetLang) {
        String reply = greetingService.buildReply(rawQuestion, targetLang);
        assistantMessage.setOriginalText(reply);
        assistantMessage.setResponseText(reply);
        assistantMessage.setConfidenceScore(1.0);
        assistantMessage.setVerificationStatus(Message.VerificationStatus.CONVERSATIONAL);
        assistantMessage.setSourcesJson("[]");
    }

    private void handleDocumentRag(
            Message assistantMessage,
            String rawQuestion,
            String effectiveSearchQuery,
            String targetLang,
            String targetLangName,
            String secondaryLang,
            List<LlmAnswerService.ChatTurn> historyTurns,
            boolean simplifyRequested
    ) {
        List<RetrievalService.RetrievedItem> retrieved = retrievalService.retrieve(effectiveSearchQuery, 4);
        double minThreshold = settingsService.getDouble("min_confidence_threshold", 0.22);
        List<RetrievalService.RetrievedItem> qualified = retrieved.stream()
                .filter(item -> item.score() >= minThreshold)
                .toList();

        if (qualified.isEmpty()) {
            String unverifiedText = translationService.getUnverifiedNotice(targetLang);
            assistantMessage.setOriginalText(unverifiedText);
            assistantMessage.setResponseText(unverifiedText);
            assistantMessage.setConfidenceScore(retrieved.isEmpty() ? 0.0 : retrieved.get(0).score());
            assistantMessage.setVerificationStatus(Message.VerificationStatus.UNVERIFIED);
            assistantMessage.setUncertaintyWarning(
                    "No verified document or FAQ met the minimum confidence threshold (" + Math.round(minThreshold * 100) + "%)."
            );
            assistantMessage.setSourcesJson("[]");
            return;
        }

        double topScore = qualified.get(0).score();
        List<String> queryTokens = retrievalService.tokenize(effectiveSearchQuery);
        LlmAnswerService.AnswerSynthesis synthesis = llmAnswerService.synthesizeDocumentRag(
                rawQuestion, effectiveSearchQuery, targetLang, targetLangName, historyTurns, qualified, queryTokens);

        boolean isPartial = synthesis.partialCoverage() || topScore < 0.34;
        assistantMessage.setVerificationStatus(
                isPartial ? Message.VerificationStatus.PARTIAL : Message.VerificationStatus.VERIFIED);
        if (isPartial) {
            assistantMessage.setUncertaintyWarning(
                    synthesis.partialReason() != null
                            ? synthesis.partialReason()
                            : "Partial match (" + Math.round(topScore * 100) + "% confidence). Please review the cited guideline pages."
            );
        }

        assistantMessage.setOriginalText(synthesis.answerText());
        assistantMessage.setResponseText(synthesis.answerText());
        assistantMessage.setConfidenceScore(topScore);

        if (simplifyRequested || settingsService.getBoolean("default_simplify_mode", false)) {
            assistantMessage.setSimplifiedText(synthesis.simplifiedText());
        }
        if (settingsService.getBoolean("enable_contradiction_check", true)) {
            assistantMessage.setContradictionWarning(contradictionDetectorService.detectContradictions(qualified));
        }

        if (secondaryLang != null && !secondaryLang.isBlank() && !secondaryLang.equalsIgnoreCase(targetLang)) {
            SupportedLanguage secLangEntity = languageService.getByCodeOrDefault(secondaryLang);
            LlmAnswerService.AnswerSynthesis secSynthesis = llmAnswerService.synthesizeDocumentRag(
                    rawQuestion, effectiveSearchQuery, secondaryLang, secLangEntity.getName(), historyTurns, qualified, queryTokens);
            assistantMessage.setSecondaryResponseLanguage(secondaryLang);
            assistantMessage.setSecondaryResponseText(secSynthesis.answerText());
        }

        assistantMessage.setSourcesJson(serializeSources(toSourceDtos(qualified)));
    }

    private void handleWebSearch(
            Message assistantMessage,
            String rawQuestion,
            String translatedQueryText,
            String detectedLang,
            String targetLang,
            String targetLangName,
            List<LlmAnswerService.ChatTurn> historyTurns,
            boolean simplifyRequested
    ) {
        boolean allowPublic = settingsService.getBoolean("enable_external_public_sources", true);
        String searchQ = !"en".equalsIgnoreCase(detectedLang) ? translatedQueryText : rawQuestion;
        WebSearchService.WebSearchResponse webRes = webSearchService.search(searchQ, targetLang, allowPublic);

        if (!webRes.success() || webRes.results().isEmpty()) {
            String msg = webRes.notice() != null ? webRes.notice() : translationService.getUnverifiedNotice(targetLang);
            assistantMessage.setOriginalText(msg);
            assistantMessage.setResponseText(msg);
            assistantMessage.setConfidenceScore(0.0);
            assistantMessage.setVerificationStatus(Message.VerificationStatus.UNVERIFIED);
            assistantMessage.setUncertaintyWarning(
                    "Live web search could not retrieve current information (" + (webRes.notice() != null ? webRes.notice() : "no results") + ")."
            );
            assistantMessage.setSourcesJson("[]");
            return;
        }

        LlmAnswerService.AnswerSynthesis synthesis = llmAnswerService.synthesizeWebAnswer(
                rawQuestion, targetLang, targetLangName, historyTurns, webRes.results(), webRes.providerUsed());

        assistantMessage.setOriginalText(synthesis.answerText());
        assistantMessage.setResponseText(synthesis.answerText());
        assistantMessage.setConfidenceScore(webRes.liveSearchConfigured() ? 0.78 : 0.60);
        assistantMessage.setVerificationStatus(Message.VerificationStatus.EXTERNAL_SOURCE);
        assistantMessage.setUncertaintyWarning(
                "Retrieved from external web source (" + webRes.providerUsed() + "). Verify time-sensitive details via the source links below."
        );
        if (simplifyRequested) {
            assistantMessage.setSimplifiedText(synthesis.simplifiedText());
        }
        assistantMessage.setSourcesJson(serializeSources(toWebSourceDtos(webRes.results(), targetLang, webRes.providerUsed())));
    }

    private void handleHybridMultiSource(
            Message assistantMessage,
            String rawQuestion,
            String effectiveSearchQuery,
            String detectedLang,
            String targetLang,
            String targetLangName,
            List<LlmAnswerService.ChatTurn> historyTurns,
            boolean simplifyRequested
    ) {
        List<RetrievalService.RetrievedItem> retrieved = retrievalService.retrieve(effectiveSearchQuery, 3);
        double minThreshold = settingsService.getDouble("min_confidence_threshold", 0.22);
        List<RetrievalService.RetrievedItem> qualifiedPdfs = retrieved.stream()
                .filter(item -> item.score() >= minThreshold)
                .toList();

        boolean allowPublic = settingsService.getBoolean("enable_external_public_sources", true);
        String searchQ = !"en".equalsIgnoreCase(detectedLang) ? effectiveSearchQuery : rawQuestion;
        WebSearchService.WebSearchResponse webRes = webSearchService.search(searchQ, targetLang, allowPublic);
        List<WebSearchService.WebSearchItem> webItems = webRes.success() ? webRes.results() : List.of();

        if (qualifiedPdfs.isEmpty() && webItems.isEmpty()) {
            String unverifiedText = translationService.getUnverifiedNotice(targetLang);
            assistantMessage.setOriginalText(unverifiedText);
            assistantMessage.setResponseText(unverifiedText);
            assistantMessage.setConfidenceScore(0.0);
            assistantMessage.setVerificationStatus(Message.VerificationStatus.UNVERIFIED);
            assistantMessage.setUncertaintyWarning("Neither verified PDFs nor external web search returned sufficient information.");
            assistantMessage.setSourcesJson("[]");
            return;
        }

        if (webItems.isEmpty()) {
            handleDocumentRag(assistantMessage, rawQuestion, effectiveSearchQuery, targetLang, targetLangName, null, historyTurns, simplifyRequested);
            return;
        }
        if (qualifiedPdfs.isEmpty()) {
            handleWebSearch(assistantMessage, rawQuestion, effectiveSearchQuery, detectedLang, targetLang, targetLangName, historyTurns, simplifyRequested);
            return;
        }

        List<String> queryTokens = retrievalService.tokenize(effectiveSearchQuery);
        LlmAnswerService.AnswerSynthesis synthesis = llmAnswerService.synthesizeHybridAnswer(
                rawQuestion, effectiveSearchQuery, targetLang, targetLangName, historyTurns, qualifiedPdfs, webItems, queryTokens);

        List<SourceReferenceDto> combinedSources = new ArrayList<>();
        combinedSources.addAll(toSourceDtos(qualifiedPdfs));
        combinedSources.addAll(toWebSourceDtos(webItems, targetLang, webRes.providerUsed()));

        assistantMessage.setOriginalText(synthesis.answerText());
        assistantMessage.setResponseText(synthesis.answerText());
        assistantMessage.setConfidenceScore(qualifiedPdfs.get(0).score());
        assistantMessage.setVerificationStatus(Message.VerificationStatus.HYBRID);
        assistantMessage.setUncertaintyWarning(
                "Combined Verified PDF documents with External Web Sources (" + webRes.providerUsed() + "). Origins are separated below."
        );
        if (simplifyRequested) {
            assistantMessage.setSimplifiedText(synthesis.simplifiedText());
        }
        assistantMessage.setSourcesJson(serializeSources(combinedSources));
    }

    private void handleUserAttachmentQuestion(
            Message assistantMessage,
            String rawQuestion,
            String fileName,
            String extractedText,
            String targetLang,
            String targetLangName,
            List<LlmAnswerService.ChatTurn> historyTurns
    ) {
        LlmAnswerService.LlmCallResult llmRes = llmAnswerService.answerWithAttachment(
                rawQuestion, fileName, extractedText, targetLang, targetLangName, historyTurns);
        if (llmRes.success() && llmRes.text() != null && !llmRes.text().isBlank()) {
            assistantMessage.setOriginalText(llmRes.text().trim());
            assistantMessage.setResponseText(llmRes.text().trim());
            assistantMessage.setConfidenceScore(null);
            assistantMessage.setVerificationStatus(Message.VerificationStatus.GENERAL_AI);
            assistantMessage.setUncertaintyWarning("Answered from your temporary uploaded file '" + fileName + "' (not stored in Admin Knowledge Base).");
        } else {
            String summary = "**Extracted Excerpt from " + fileName + ":**\n\n"
                    + documentProcessingService.simplifyText(extractedText)
                    + "\n\n*(AI synthesis unavailable: " + (llmRes.errorMessage() != null ? llmRes.errorMessage() : "unconfigured") + ")*";
            assistantMessage.setOriginalText(summary);
            assistantMessage.setResponseText(summary);
            assistantMessage.setConfidenceScore(null);
            assistantMessage.setVerificationStatus(Message.VerificationStatus.PARTIAL);
            assistantMessage.setUncertaintyWarning("AI synthesis unavailable (" + llmRes.errorCode() + "); showing extracted key points from your uploaded file.");
        }
        assistantMessage.setSourcesJson("[]");
    }

    private void handleGeneralAi(
            Message assistantMessage,
            String rawQuestion,
            String targetLang,
            String targetLangName,
            List<LlmAnswerService.ChatTurn> historyTurns
    ) {
        Optional<MathEvaluationService.MathResult> mathOpt = mathEvaluationService.tryEvaluate(rawQuestion);
        String mathHint = mathOpt.map(m -> "[Verified Calculator Tool Result: " + m.expression() + " = " + m.formattedResult() + "]").orElse(null);

        LlmAnswerService.LlmCallResult llmRes = llmAnswerService.answerGeneralAi(
                rawQuestion, targetLang, targetLangName, historyTurns, mathHint);

        if (llmRes.success() && llmRes.text() != null && !llmRes.text().isBlank()) {
            assistantMessage.setOriginalText(llmRes.text().trim());
            assistantMessage.setResponseText(llmRes.text().trim());
            assistantMessage.setConfidenceScore(null);
            assistantMessage.setVerificationStatus(Message.VerificationStatus.GENERAL_AI);
            assistantMessage.setUncertaintyWarning(
                    "Generated by configured AI (" + llmAnswerService.getConfiguredProviderLabel()
                            + ") — not retrieved from uploaded institutional PDFs."
            );
            assistantMessage.setSourcesJson("[]");
        } else if (mathOpt.isPresent()) {
            MathEvaluationService.MathResult mr = mathOpt.get();
            String calcReply = "**Calculated Result:** `" + mr.expression() + " = " + mr.formattedResult() + "`";
            assistantMessage.setOriginalText(calcReply);
            assistantMessage.setResponseText(calcReply);
            assistantMessage.setConfidenceScore(null);
            assistantMessage.setVerificationStatus(Message.VerificationStatus.GENERAL_AI);
            assistantMessage.setUncertaintyWarning("Computed via built-in deterministic math calculator.");
            assistantMessage.setSourcesJson("[]");
        } else {
            String notice = llmRes.errorMessage() != null ? llmRes.errorMessage()
                    : "External AI provider is currently unavailable.";
            assistantMessage.setOriginalText(notice);
            assistantMessage.setResponseText(notice);
            assistantMessage.setConfidenceScore(0.0);
            assistantMessage.setVerificationStatus(Message.VerificationStatus.UNVERIFIED);
            assistantMessage.setUncertaintyWarning(
                    "General AI unavailable (" + (llmRes.errorCode() != null ? llmRes.errorCode() : "ERROR") + "). No simulated AI answer was generated."
            );
            assistantMessage.setSourcesJson("[]");
        }
    }

    private List<SourceReferenceDto> toSourceDtos(List<RetrievalService.RetrievedItem> items) {
        return items.stream()
                .map(item -> new SourceReferenceDto(
                        item.documentId(),
                        item.title(),
                        item.fileName(),
                        item.pageNumber(),
                        item.sectionHeading(),
                        item.sourceOrganization(),
                        item.sourceUrl(),
                        item.languageCode(),
                        item.score(),
                        truncate(item.content(), 320),
                        item.sourceType()
                ))
                .toList();
    }

    private List<SourceReferenceDto> toWebSourceDtos(List<WebSearchService.WebSearchItem> items, String lang, String provider) {
        return items.stream()
                .map(w -> new SourceReferenceDto(
                        null,
                        w.title(),
                        provider + " • " + w.domain(),
                        1,
                        w.officialSource() ? "Official Web Domain" : "Web Reference",
                        w.domain(),
                        w.url(),
                        lang,
                        w.officialSource() ? 0.80 : 0.65,
                        truncate(w.snippet(), 300),
                        "EXTERNAL_API"
                ))
                .toList();
    }

    private boolean isFollowUpQuestion(String q) {
        if (q == null) return false;
        String lower = " " + q.toLowerCase(Locale.ROOT).replaceAll("[?!.,]+", " ") + " ";
        boolean hasPronounRef = lower.matches(".*\\b(it|its|this|that|they|them|their|those|there|such)\\b.*");
        boolean hasFollowUpCue = lower.contains("what about") || lower.contains("how about")
                || lower.contains("tell me more") || lower.contains("explain more")
                || lower.contains("and what") || lower.contains("more details")
                || lower.startsWith(" and ");
        boolean shortUnderspecified = q.trim().split("\\s+").length <= 5
                && (lower.contains("deadline") || lower.contains("income") || lower.contains("fee")
                || lower.contains("amount") || lower.contains("documents") || lower.contains("eligibility"));
        return hasPronounRef || hasFollowUpCue || shortUnderspecified;
    }

    private String serializeSources(List<SourceReferenceDto> sources) {
        try {
            return objectMapper.writeValueAsString(sources);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private List<SourceReferenceDto> deserializeSources(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private ConversationDto toConversationDto(Conversation c) {
        int msgCount = c.getId() != null ? (int) messageRepository.countByConversationId(c.getId()) : 0;
        return new ConversationDto(
                c.getId(),
                c.getTitle(),
                c.getPreferredLanguage(),
                c.getSecondaryLanguage(),
                c.getCreatedAt(),
                c.getUpdatedAt(),
                msgCount
        );
    }

    public MessageDto toMessageDto(Message m) {
        return new MessageDto(
                m.getId(),
                m.getConversation().getId(),
                m.getSenderType().name(),
                m.getOriginalText(),
                m.getDetectedLanguage(),
                m.getDetectionMethod(),
                m.isCodeMixed(),
                m.getTranslatedInputText(),
                m.getResponseText(),
                m.getResponseLanguage(),
                m.getSecondaryResponseText(),
                m.getSecondaryResponseLanguage(),
                m.getSimplifiedText(),
                m.getConfidenceScore(),
                m.getVerificationStatus() != null ? m.getVerificationStatus().name() : null,
                m.getUncertaintyWarning(),
                m.getContradictionWarning(),
                deserializeSources(m.getSourcesJson()),
                m.getInputMode().name(),
                m.getResponseTimeMs(),
                m.getCreatedAt()
        );
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
