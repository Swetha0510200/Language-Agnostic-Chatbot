package com.lac.chatbot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lac.chatbot.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Configurable AI Provider & RAG Synthesis Service.
 * Supports Ollama (local models like qwen3:4b), Gemini, OpenAI, Groq, and OpenAI-compatible endpoints.
 * Strips reasoning/thinking tags so only final answers reach users, and never fakes responses on failure.
 */
@Service
public class LlmAnswerService {

    private static final Logger log = LoggerFactory.getLogger(LlmAnswerService.class);
    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[.!?।\\n])\\s+");

    public enum QuestionIntent {
        ELIGIBILITY, APPLICATION_PROCESS, DOCUMENTS, AMOUNT_BENEFIT, DEADLINE_RENEWAL, GENERAL
    }

    public record ChatTurn(String role, String content) {}

    public record LlmCallResult(boolean success, String text, String errorCode, String errorMessage, Integer evalTokens, Long inferenceDurationMs) {
        public LlmCallResult(boolean success, String text, String errorCode, String errorMessage) {
            this(success, text, errorCode, errorMessage, null, null);
        }
    }

    public interface StreamCallbacks {
        void onStage(String stage, String label);
        void onDelta(String token);
    }

    private static final Pattern META_MONOLOGUE_START = Pattern.compile(
            "(?i)^\\s*(?:okay|ok|hmm|well|wait|let me think|let's see|let me check|let me structure|i need to|we are (?:to|going to)|the user (?:asked|wants|is asking)|first, i (?:need|should))\\b.*");

    public record AnswerSynthesis(
            String answerText,
            String simplifiedText,
            boolean usedExternalLlm,
            boolean partialCoverage,
            String partialReason,
            String llmNotice
    ) {}

    private static final Map<String, String> GLOSSARY_EXPLANATIONS = Map.of(
            "dbt", "DBT (Direct Benefit Transfer) sends scholarship funds directly into the student's Aadhaar-linked bank account.",
            "pfms", "PFMS (Public Financial Management System) tracks and verifies government scholarship disbursements.",
            "percentile", "Percentile shows the percentage of board examinees you scored above (e.g., 80th percentile means top 20%).",
            "aadhaar", "Aadhaar seeding links your 12-digit Aadhaar ID with your active bank account for direct payment.",
            "nodal officer", "A Nodal Officer is the designated institutional or state official who verifies your submitted application.",
            "means-cum-merit", "Means-cum-merit combines academic performance (merit) with family income limits (means).",
            "domicile", "Domicile refers to your permanent state of residence verified by an official certificate."
    );

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final TranslationService translationService;
    private final DocumentProcessingService documentProcessingService;
    private final HttpClient httpClient;

    public LlmAnswerService(
            AppProperties appProperties,
            ObjectMapper objectMapper,
            TranslationService translationService,
            DocumentProcessingService documentProcessingService
    ) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.translationService = translationService;
        this.documentProcessingService = documentProcessingService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(12))
                .build();
    }

    public boolean isConfigured() {
        return appProperties.getLlm().isConfigured();
    }

    public String getConfiguredProviderLabel() {
        return appProperties.getLlm().getProvider() + " / " + appProperties.getLlm().getModel();
    }

    public AnswerSynthesis synthesizeDocumentRag(
            String userQuestion,
            String searchQuery,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns,
            List<RetrievalService.RetrievedItem> retrievedItems,
            List<String> queryTokens
    ) {
        return synthesizeDocumentRag(userQuestion, searchQuery, targetLangCode, targetLangName,
                historyTurns, retrievedItems, queryTokens, null, null);
    }

    public AnswerSynthesis synthesizeDocumentRag(
            String userQuestion,
            String searchQuery,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns,
            List<RetrievalService.RetrievedItem> retrievedItems,
            List<String> queryTokens,
            StreamCallbacks callbacks,
            AtomicBoolean cancelled
    ) {
        QuestionIntent intent = classifyIntent(searchQuery);
        List<RetrievalService.RetrievedItem> coherentItems = filterCoherentItems(searchQuery, retrievedItems);

        if (isConfigured() && !coherentItems.isEmpty()) {
            boolean isLocalOllama = "ollama".equalsIgnoreCase(appProperties.getLlm().getProvider().trim());
            int maxChunks = isLocalOllama ? Math.min(4, coherentItems.size()) : coherentItems.size();
            int maxCharsPerChunk = isLocalOllama ? 850 : 1500;

            StringBuilder context = new StringBuilder();
            for (int i = 0; i < maxChunks; i++) {
                RetrievalService.RetrievedItem item = coherentItems.get(i);
                String excerpt = cleanPdfArtifacts(item.content());
                if (excerpt.length() > maxCharsPerChunk) {
                    excerpt = excerpt.substring(0, maxCharsPerChunk) + "...";
                }
                context.append(String.format("[%s, p.%d]\n%s\n\n",
                        item.title(), item.pageNumber(), excerpt));
            }
            String systemPrompt = """
                    You are a concise assistant answering strictly from the verified PDF passages.
                    %s
                    Answer directly with short paragraphs and bullet points, preserving exact eligibility conditions, fresh vs renewal rules, amounts, and limits. Cite passages inline as [Document Title, p.X]. Keep internal reasoning very brief (2 sentences max).
                    """.formatted(buildLanguageDirective(targetLangCode, targetLangName));

            List<ChatTurn> trimmedHistory = trimHistoryForModel(historyTurns, isLocalOllama ? 2 : 6, isLocalOllama ? 220 : 600);
            String userPrompt = "Verified Document Passages:\n" + context + "\nUser Question: " + userQuestion;
            LlmCallResult llmRes = callbacks != null
                    ? invokeChatModelStream(systemPrompt, trimmedHistory, userPrompt, callbacks, cancelled)
                    : invokeChatModel(systemPrompt, trimmedHistory, userPrompt);
            if (cancelled != null && cancelled.get()) {
                return new AnswerSynthesis("", "", false, false, null, "Generation stopped by user.");
            }
            if (llmRes.success() && llmRes.text() != null && !llmRes.text().isBlank()) {
                String answer = llmRes.text().trim();
                boolean partial = answer.toLowerCase(Locale.ROOT).contains("partial")
                        || answer.toLowerCase(Locale.ROOT).contains("does not specify")
                        || answer.toLowerCase(Locale.ROOT).contains("not mention");
                return new AnswerSynthesis(
                        answer,
                        documentProcessingService.simplifyText(answer),
                        true,
                        partial,
                        partial ? "Some details requested may not be explicitly covered in the cited PDF pages." : null,
                        "Synthesized via " + appProperties.getLlm().getProvider() + " (" + appProperties.getLlm().getModel() + ")."
                );
            }
            log.warn("LLM RAG synthesis unavailable ({}), falling back to local structured RAG.", llmRes.errorMessage());
        }

        AnswerSynthesis local = buildStructuredLocalRagAnswer(intent, targetLangCode, targetLangName, coherentItems, queryTokens);
        if (callbacks != null && local.answerText() != null && !local.answerText().isBlank()) {
            callbacks.onDelta(local.answerText());
        }
        return local;
    }

    public AnswerSynthesis synthesizeWebAnswer(
            String userQuestion,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns,
            List<WebSearchService.WebSearchItem> webItems,
            String searchProvider
    ) {
        return synthesizeWebAnswer(userQuestion, targetLangCode, targetLangName, historyTurns, webItems, searchProvider, null, null);
    }

    public AnswerSynthesis synthesizeWebAnswer(
            String userQuestion,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns,
            List<WebSearchService.WebSearchItem> webItems,
            String searchProvider,
            StreamCallbacks callbacks,
            AtomicBoolean cancelled
    ) {
        if (isConfigured()) {
            StringBuilder ctx = new StringBuilder();
            for (int i = 0; i < webItems.size(); i++) {
                WebSearchService.WebSearchItem w = webItems.get(i);
                ctx.append(String.format("[Web Source %d | Title: %s | URL: %s | Official: %s]\n%s\n\n",
                        i + 1, w.title(), w.url(), w.officialSource(), w.snippet()));
            }
            String systemPrompt = """
                    You are an accurate multilingual assistant answering using retrieved web search results.
                    STRICT RULES:
                    1. %s
                    2. Base your answer strictly on the retrieved web snippets below. Do NOT fabricate facts or URLs.
                    3. Include clickable Markdown links [Source Title](URL) for sources used.
                    4. Clearly organize the answer with concise bullet points.
                    """.formatted(buildLanguageDirective(targetLangCode, targetLangName));
            String userPrompt = "Web Search Results (" + searchProvider + "):\n" + ctx + "\nUser Question: " + userQuestion;
            LlmCallResult res = callbacks != null
                    ? invokeChatModelStream(systemPrompt, historyTurns, userPrompt, callbacks, cancelled)
                    : invokeChatModel(systemPrompt, historyTurns, userPrompt);
            if (cancelled != null && cancelled.get()) {
                return new AnswerSynthesis("", "", false, false, null, "Generation stopped by user.");
            }
            if (res.success() && res.text() != null && !res.text().isBlank()) {
                return new AnswerSynthesis(res.text().trim(), documentProcessingService.simplifyText(res.text()),
                        true, false, null, null);
            }
        }

        // Clean structured fallback from retrieved web items
        StringBuilder sb = new StringBuilder();
        sb.append("**Web Search Results (").append(searchProvider).append("):**\n\n");
        for (WebSearchService.WebSearchItem w : webItems) {
            sb.append("- **[").append(w.title()).append("](").append(w.url()).append(")**: ")
                    .append(w.snippet()).append("\n");
        }
        String rawText = sb.toString().trim();
        TranslationService.TranslationOutcome translated = translateOutcomeIfPossible(rawText, "en", targetLangCode, targetLangName);
        String finalText = translated.text();
        if (translated.notice() != null && !"en".equalsIgnoreCase(targetLangCode)) {
            finalText += "\n\n*" + translated.notice() + "*";
        }
        if (callbacks != null) {
            callbacks.onDelta(finalText);
        }
        return new AnswerSynthesis(finalText, documentProcessingService.simplifyText(finalText),
                false, false, null, null);
    }

    public AnswerSynthesis synthesizeHybridAnswer(
            String userQuestion,
            String searchQuery,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns,
            List<RetrievalService.RetrievedItem> pdfItems,
            List<WebSearchService.WebSearchItem> webItems,
            List<String> queryTokens
    ) {
        return synthesizeHybridAnswer(userQuestion, searchQuery, targetLangCode, targetLangName,
                historyTurns, pdfItems, webItems, queryTokens, null, null);
    }

    public AnswerSynthesis synthesizeHybridAnswer(
            String userQuestion,
            String searchQuery,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns,
            List<RetrievalService.RetrievedItem> pdfItems,
            List<WebSearchService.WebSearchItem> webItems,
            List<String> queryTokens,
            StreamCallbacks callbacks,
            AtomicBoolean cancelled
    ) {
        List<RetrievalService.RetrievedItem> coherentPdf = filterCoherentItems(searchQuery, pdfItems);
        if (isConfigured()) {
            StringBuilder ctx = new StringBuilder();
            ctx.append("=== VERIFIED PDF DOCUMENTS ===\n");
            for (int i = 0; i < Math.min(4, coherentPdf.size()); i++) {
                RetrievalService.RetrievedItem item = coherentPdf.get(i);
                String excerpt = cleanPdfArtifacts(item.content());
                if (excerpt.length() > 700) excerpt = excerpt.substring(0, 700) + "...";
                ctx.append(String.format("[PDF %d | %s, p.%d]\n%s\n\n", i + 1, item.title(), item.pageNumber(), excerpt));
            }
            ctx.append("=== EXTERNAL WEB SOURCES ===\n");
            for (int i = 0; i < webItems.size(); i++) {
                WebSearchService.WebSearchItem w = webItems.get(i);
                ctx.append(String.format("[Web %d | %s | %s]\n%s\n\n", i + 1, w.title(), w.url(), w.snippet()));
            }
            String systemPrompt = """
                    You are a multilingual assistant combining verified PDF guidelines with external web updates.
                    STRICT RULES:
                    1. %s
                    2. Separate your answer into two clear headings:
                       - **From Verified PDF Documents** (cite [Document Title, p.X])
                       - **From Web Sources** (cite [Source Title](URL))
                    3. Never fabricate citations or merge unverified web claims as PDF facts.
                    """.formatted(buildLanguageDirective(targetLangCode, targetLangName));
            String userPrompt = ctx + "\nUser Question: " + userQuestion;
            LlmCallResult res = callbacks != null
                    ? invokeChatModelStream(systemPrompt, historyTurns, userPrompt, callbacks, cancelled)
                    : invokeChatModel(systemPrompt, historyTurns, userPrompt);
            if (cancelled != null && cancelled.get()) {
                return new AnswerSynthesis("", "", false, false, null, "Generation stopped by user.");
            }
            if (res.success() && res.text() != null && !res.text().isBlank()) {
                return new AnswerSynthesis(res.text().trim(), documentProcessingService.simplifyText(res.text()),
                        true, false, null, null);
            }
        }

        // Local structured hybrid combination
        AnswerSynthesis pdfPart = buildStructuredLocalRagAnswer(
                classifyIntent(searchQuery), targetLangCode, targetLangName, coherentPdf, queryTokens);
        StringBuilder combined = new StringBuilder();
        combined.append("### From Verified PDF Documents\n").append(pdfPart.answerText());
        if (!webItems.isEmpty()) {
            combined.append("\n\n### From Web Sources\n");
            for (WebSearchService.WebSearchItem w : webItems) {
                combined.append("- **[").append(w.title()).append("](").append(w.url()).append(")**: ")
                        .append(w.snippet()).append("\n");
            }
        }
        String text = combined.toString().trim();
        if (callbacks != null) {
            callbacks.onDelta(text);
        }
        return new AnswerSynthesis(text, documentProcessingService.simplifyText(text),
                false, pdfPart.partialCoverage(), pdfPart.partialReason(), null);
    }

    public record ImageAnalysisResult(boolean supported, String modelUsed, String errorCode, String content) {}

    public LlmCallResult answerGeneralAi(
            String question,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns
    ) {
        return answerGeneralAi(question, targetLangCode, targetLangName, historyTurns, null,
                KnowledgeRouterService.KnowledgeRoute.GENERAL_AI, null, null, null);
    }

    public LlmCallResult answerGeneralAi(
            String question,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns,
            String verifiedMathNote
    ) {
        return answerGeneralAi(question, targetLangCode, targetLangName, historyTurns, verifiedMathNote,
                KnowledgeRouterService.KnowledgeRoute.GENERAL_AI, null, null, null);
    }

    public LlmCallResult answerGeneralAi(
            String question,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns,
            String verifiedMathNote,
            KnowledgeRouterService.KnowledgeRoute route,
            String memoryBlock,
            StreamCallbacks callbacks,
            AtomicBoolean cancelled
    ) {
        if (!isConfigured()) {
            return new LlmCallResult(
                    false,
                    null,
                    "NOT_CONFIGURED",
                    "AI provider is not configured (set LLM_PROVIDER=ollama with `ollama pull qwen3:4b`, or configure a cloud LLM_API_KEY in .env)."
            );
        }

        String systemPrompt = buildRouteSystemPrompt(route, targetLangCode, targetLangName, memoryBlock);
        String effectivePrompt = (verifiedMathNote != null && !verifiedMathNote.isBlank())
                ? question + "\n\n" + verifiedMathNote
                : question;
        return callbacks != null
                ? invokeChatModelStream(systemPrompt, historyTurns, effectivePrompt, callbacks, cancelled)
                : invokeChatModel(systemPrompt, historyTurns, effectivePrompt);
    }

    private String buildRouteSystemPrompt(
            KnowledgeRouterService.KnowledgeRoute route,
            String targetLangCode,
            String targetLangName,
            String memoryBlock
    ) {
        String langRule = buildLanguageDirective(targetLangCode, targetLangName);
        KnowledgeRouterService.KnowledgeRoute effRoute =
                route != null ? route : KnowledgeRouterService.KnowledgeRoute.GENERAL_AI;
        String routeGuidance = switch (effRoute) {
            case CODING -> "You are a Java/programming tutor. Keep internal reasoning brief (2 sentences max). Write a complete, working solution in ```language (for Java programs, start with `import java.util.Scanner;` and `class Main { public static void main(String[] args) ... }`), then explain briefly in 2 sentences.";
            case MATHEMATICS -> "You are a math tutor. Keep internal reasoning very brief (2 sentences max). Solve with clear, concise steps.";
            case LOGICAL_REASONING -> "You are a concise logic assistant. Keep internal reasoning very brief (2 sentences max). Start directly with Yes, No, or Cannot conclude, followed by a brief 2-line proof.";
            case TRANSLATION -> "You are a translator. Keep internal reasoning brief (1 sentence max). Output only the natural translation.";
            case SUMMARIZATION -> "Keep internal reasoning brief (1 sentence max). Summarize in crisp bullet points.";
            default -> "You are a helpful AI assistant. Keep internal reasoning brief (2 sentences max). Give a clear, direct answer in 2-5 short sentences or crisp bullets.";
        };
        StringBuilder sb = new StringBuilder();
        sb.append(routeGuidance).append(" ").append(langRule);
        if (effRoute == KnowledgeRouterService.KnowledgeRoute.GENERAL_AI
                && memoryBlock != null && !memoryBlock.isBlank()) {
            sb.append("\n").append(memoryBlock.trim());
        }
        return sb.toString();
    }

    public LlmCallResult answerWithAttachment(
            String question,
            String fileName,
            String extractedText,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns
    ) {
        return answerWithAttachment(question, fileName, extractedText, targetLangCode, targetLangName, historyTurns, null, null);
    }

    public LlmCallResult answerWithAttachment(
            String question,
            String fileName,
            String extractedText,
            String targetLangCode,
            String targetLangName,
            List<ChatTurn> historyTurns,
            StreamCallbacks callbacks,
            AtomicBoolean cancelled
    ) {
        if (!isConfigured()) {
            return new LlmCallResult(false, null, "NOT_CONFIGURED", "AI provider is not configured.");
        }
        String snippet = extractedText != null && extractedText.length() > 4500
                ? extractedText.substring(0, 4500) + "..."
                : (extractedText != null ? extractedText : "");
        String systemPrompt = """
                You are a helpful document assistant analyzing a user-uploaded file.
                STRICT RULES:
                1. %s
                2. Answer strictly from the attached document text below (and conversation context).
                3. Keep answers clear and structured; cite [Page X] markers when present.
                4. If missing from the file, state so clearly.
                5. Output ONLY the final answer.
                """.formatted(buildLanguageDirective(targetLangCode, targetLangName));
        String prompt = "Attached Document (" + fileName + "):\n" + snippet + "\n\nUser Request: " + question;
        return callbacks != null
                ? invokeChatModelStream(systemPrompt, historyTurns, prompt, callbacks, cancelled)
                : invokeChatModel(systemPrompt, historyTurns, prompt);
    }

    public ImageAnalysisResult analyzeImage(
            byte[] imageBytes,
            String mimeType,
            String userPrompt,
            String targetLangCode,
            String targetLangName
    ) {
        String provider = appProperties.getLlm().getProvider() != null
                ? appProperties.getLlm().getProvider().trim().toLowerCase(Locale.ROOT)
                : "none";
        String textModel = appProperties.getLlm().getModel() != null ? appProperties.getLlm().getModel() : "qwen3:4b";
        String visionModel = appProperties.getLlm().getVisionModel() != null
                ? appProperties.getLlm().getVisionModel().trim() : "";

        if (!"ollama".equals(provider) || visionModel.isBlank()) {
            return new ImageAnalysisResult(
                    false,
                    textModel,
                    "VISION_MODEL_NOT_CONFIGURED",
                    "Current text model (" + textModel + ") does not support image understanding. To enable local image analysis & OCR, run `ollama pull qwen2.5vl:3b` (or `ollama pull llava`) and set `OLLAMA_VISION_MODEL=qwen2.5vl:3b` in `.env`."
            );
        }

        try {
            String baseUrl = (appProperties.getLlm().getBaseUrl() != null && !appProperties.getLlm().getBaseUrl().isBlank())
                    ? appProperties.getLlm().getBaseUrl().replaceAll("/+$", "")
                    : "http://localhost:11434";

            HttpRequest tagsReq = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/tags"))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            HttpResponse<String> tagsRes = httpClient.send(tagsReq, HttpResponse.BodyHandlers.ofString());
            boolean installed = tagsRes.statusCode() == 200 && tagsRes.body().contains(visionModel);
            if (!installed) {
                return new ImageAnalysisResult(
                        false,
                        visionModel,
                        "VISION_MODEL_NOT_INSTALLED",
                        "Configured vision model `" + visionModel + "` is not installed in Ollama at " + baseUrl
                                + ". Run `ollama pull " + visionModel + "` first."
                );
            }

            String base64 = Base64.getEncoder().encodeToString(imageBytes);
            String prompt = (userPrompt != null && !userPrompt.isBlank())
                    ? userPrompt.trim()
                    : "Describe this image clearly and extract any visible text.";

            Map<String, Object> userMsg = new LinkedHashMap<>();
            userMsg.put("role", "user");
            userMsg.put("content", buildLanguageDirective(targetLangCode, targetLangName) + "\n\n" + prompt);
            userMsg.put("images", List.of(base64));

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", visionModel);
            payload.put("stream", false);
            payload.put("options", Map.of("temperature", 0.2, "num_predict", 700));
            payload.put("messages", List.of(userMsg));

            HttpRequest chatReq = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/chat"))
                    .timeout(Duration.ofSeconds(getTimeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> res = httpClient.send(chatReq, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                return new ImageAnalysisResult(false, visionModel, "PROVIDER_ERROR",
                        "Ollama vision model returned HTTP " + res.statusCode() + ".");
            }
            String text = stripThinkingContent(objectMapper.readTree(res.body()).path("message").path("content").asText(""));
            if (text.isBlank()) {
                return new ImageAnalysisResult(false, visionModel, "EMPTY_RESPONSE",
                        "Vision model returned an empty description.");
            }
            return new ImageAnalysisResult(true, visionModel, null, text);
        } catch (Exception ex) {
            return new ImageAnalysisResult(false, visionModel, "VISION_UNAVAILABLE",
                    "Could not reach Ollama vision service: " + ex.getMessage());
        }
    }

    public LlmCallResult translateWithLlm(String text, String sourceLangName, String targetLangName) {
        if (!isConfigured() || text == null || text.isBlank()) {
            return new LlmCallResult(false, null, "NOT_CONFIGURED", "LLM not configured for translation.");
        }
        String systemPrompt = """
                You are a precise translator.
                Translate the provided text from %s into natural, grammatically correct %s.
                Preserve numbers, rupee amounts, dates, Markdown formatting, and [Document, p.X] citations accurately.
                Output ONLY the %s translation—never include the original %s text alongside or underneath.
                """.formatted(sourceLangName, targetLangName, targetLangName, sourceLangName);
        return invokeChatModel(systemPrompt, List.of(), text);
    }

    private AnswerSynthesis buildStructuredLocalRagAnswer(
            QuestionIntent intent,
            String targetLangCode,
            String targetLangName,
            List<RetrievalService.RetrievedItem> items,
            List<String> queryTokens
    ) {
        Set<String> qSet = new HashSet<>(queryTokens);
        Set<String> intentTerms = getIntentTerms(intent);

        record CandidateSentence(String cleanText, double score, String citation, boolean matchesIntent) {}
        List<CandidateSentence> candidates = new ArrayList<>();

        for (RetrievalService.RetrievedItem item : items) {
            String citation = String.format("[%s, p.%d]", item.title(), item.pageNumber());
            String cleanedChunk = cleanPdfArtifacts(item.content());
            String[] rawSentences = SENTENCE_SPLIT.split(cleanedChunk);

            for (String raw : rawSentences) {
                String sentence = normalizeSentence(raw);
                if (!isReadableSentence(sentence)) continue;

                String lower = sentence.toLowerCase(Locale.ROOT);
                long qHits = qSet.stream().filter(lower::contains).count();
                boolean intentHit = intentTerms.stream().anyMatch(lower::contains);
                boolean hasConcreteFact = lower.matches(".*(\\d+%|rs\\.?|₹|\\d{4}|lakh|eligible|apply|nsp|portal|certificate|renewal).*");
                boolean isCoreEligibility = intent == QuestionIntent.ELIGIBILITY
                        && (lower.contains("80th") || lower.contains("percentile") || lower.contains("income")
                        || lower.contains("eligible") || lower.contains("pursuing") || lower.contains("criteria"));
                boolean isEdgeCasePenalty = intent == QuestionIntent.ELIGIBILITY
                        && (lower.contains("missed") || lower.contains("grievance") || lower.contains("refund"));

                double score = item.score() * 0.45
                        + Math.min(0.32, qHits * 0.11)
                        + (intentHit ? 0.22 : 0.0)
                        + (hasConcreteFact ? 0.10 : 0.0)
                        + (isCoreEligibility ? 0.18 : 0.0)
                        - (isEdgeCasePenalty ? 0.15 : 0.0);

                candidates.add(new CandidateSentence(sentence, score, citation, intentHit));
            }
        }

        candidates.sort((a, b) -> Double.compare(b.score(), a.score()));

        List<CandidateSentence> selected = new ArrayList<>();
        List<Set<String>> selectedTokenSets = new ArrayList<>();
        for (CandidateSentence cs : candidates) {
            Set<String> tokens = new HashSet<>(Arrays.asList(cs.cleanText().toLowerCase(Locale.ROOT).split("\\W+")));
            tokens.removeIf(t -> t.length() < 3);
            if (hasHighOverlap(tokens, selectedTokenSets)) {
                continue;
            }
            selected.add(cs);
            selectedTokenSets.add(tokens);
            if (selected.size() >= 4) break;
        }

        boolean partialCoverage = intent != QuestionIntent.GENERAL
                && selected.stream().noneMatch(CandidateSentence::matchesIntent);
        String partialReason = partialCoverage
                ? "The retrieved documents relate to your topic but do not explicitly cover all " + formatIntentLabel(intent) + " details."
                : null;

        StringBuilder englishBody = new StringBuilder();
        englishBody.append(getIntentOpening(intent)).append("\n\n");

        if (selected.isEmpty() && !items.isEmpty()) {
            RetrievalService.RetrievedItem top = items.get(0);
            String fallbackText = cleanPdfArtifacts(top.content());
            if (fallbackText.length() > 320) fallbackText = fallbackText.substring(0, 317) + "...";
            englishBody.append("- ").append(fallbackText).append(" [").append(top.title()).append(", p.").append(top.pageNumber()).append("]");
        } else {
            for (CandidateSentence cs : selected) {
                englishBody.append("- ").append(cs.cleanText()).append(" ").append(cs.citation()).append("\n");
            }
        }

        String combinedLower = englishBody.toString().toLowerCase(Locale.ROOT);
        List<String> termNotes = new ArrayList<>();
        for (Map.Entry<String, String> entry : GLOSSARY_EXPLANATIONS.entrySet()) {
            if (combinedLower.contains(entry.getKey())) {
                termNotes.add("- " + entry.getValue());
                if (termNotes.size() >= 2) break;
            }
        }
        if (!termNotes.isEmpty()) {
            englishBody.append("\n**Key Terms Explained:**\n").append(String.join("\n", termNotes));
        }

        String sourceLang = items.get(0).languageCode();
        String englishText = englishBody.toString().trim();
        TranslationService.TranslationOutcome translated = translateOutcomeIfPossible(
                englishText, sourceLang, targetLangCode, targetLangName);

        StringBuilder finalAnswer = new StringBuilder();
        if (translated.translated()) {
            finalAnswer.append(translated.text());
        } else {
            if (!"en".equalsIgnoreCase(targetLangCode) && translated.notice() != null) {
                finalAnswer.append(translationService.getLocalizedTranslationUnavailablePrefix(targetLangCode))
                        .append("\n\n");
            }
            finalAnswer.append("**").append(translationService.getVerifiedHeader("en")).append(":**\n\n")
                    .append(englishText);
        }

        String out = finalAnswer.toString();
        return new AnswerSynthesis(
                out,
                documentProcessingService.simplifyText(out),
                false,
                partialCoverage,
                partialReason,
                null
        );
    }

    private TranslationService.TranslationOutcome translateOutcomeIfPossible(
            String text,
            String sourceLangCode,
            String targetLangCode,
            String targetLangName
    ) {
        if (sourceLangCode != null && sourceLangCode.equalsIgnoreCase(targetLangCode)) {
            return new TranslationService.TranslationOutcome(text, false, false, null);
        }
        // 1. Try BHASHINI first if configured
        TranslationService.TranslationOutcome bhashiniOutcome = translationService.translate(text, sourceLangCode, targetLangCode);
        if (bhashiniOutcome.translated()) {
            return bhashiniOutcome;
        }
        // 2. Try configured multilingual LLM if available
        if (isConfigured()) {
            LlmCallResult llmTrans = translateWithLlm(text, "English", targetLangName);
            if (llmTrans.success() && llmTrans.text() != null && !llmTrans.text().isBlank()) {
                return new TranslationService.TranslationOutcome(
                        llmTrans.text().trim(), true, true,
                        "Translated via configured AI model (" + appProperties.getLlm().getModel() + ")");
            }
        }
        return bhashiniOutcome;
    }

    private boolean hasHighOverlap(Set<String> candidate, List<Set<String>> existing) {
        if (candidate.isEmpty()) return true;
        for (Set<String> prev : existing) {
            long shared = candidate.stream().filter(prev::contains).count();
            double ratio = (double) shared / Math.min(candidate.size(), prev.size());
            if (ratio >= 0.65) {
                return true;
            }
        }
        return false;
    }

    private String buildLanguageDirective(String targetLangCode, String targetLangName) {
        String code = targetLangCode != null ? targetLangCode.toLowerCase(Locale.ROOT) : "en";
        return switch (code) {
            case "en" -> "Reply in English.";
            case "ta" -> "Write the final answer strictly in natural Tamil (தமிழ்) script only.";
            case "hi" -> "Write the final answer strictly in natural Hindi (हिन्दी) Devanagari script only.";
            case "te" -> "Write the final answer strictly in natural Telugu (తెలుగు) script only.";
            case "ml" -> "Write the final answer strictly in natural Malayalam (മലയാളം) script only.";
            default -> "Reply strictly in " + (targetLangName != null ? targetLangName : code) + ".";
        };
    }

    private List<RetrievalService.RetrievedItem> filterCoherentItems(
            String query,
            List<RetrievalService.RetrievedItem> items
    ) {
        if (items == null || items.size() <= 1) {
            return items != null ? items : List.of();
        }
        String qLower = query != null ? query.toLowerCase(Locale.ROOT) : "";
        RetrievalService.RetrievedItem top = items.get(0);

        // If the query explicitly mentions a named scheme (e.g. pm-usp, pm-usha, sjsgc, nsp),
        // prefer chunks from matching documents to avoid mixing unrelated scholarship rules.
        String[] namedSchemes = {"pm-usp", "pmusp", "central sector", "pm-usha", "sjsgc", "savitribai", "single girl", "pwd", "scheduled tribe"};
        for (String marker : namedSchemes) {
            if (qLower.contains(marker)) {
                List<RetrievalService.RetrievedItem> schemeMatched = items.stream()
                        .filter(i -> i.title().toLowerCase(Locale.ROOT).contains(marker)
                                || i.content().toLowerCase(Locale.ROOT).contains(marker))
                        .toList();
                if (!schemeMatched.isEmpty()) {
                    return schemeMatched;
                }
            }
        }

        double minKeepScore = Math.max(0.28, top.score() * 0.65);
        List<RetrievalService.RetrievedItem> filtered = new ArrayList<>();
        for (RetrievalService.RetrievedItem item : items) {
            if (filtered.isEmpty() || item.documentId().equals(top.documentId()) || item.score() >= minKeepScore) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    private LlmCallResult invokeChatModel(String systemPrompt, List<ChatTurn> historyTurns, String userPrompt) {
        return invokeChatModelStream(systemPrompt, historyTurns, userPrompt, null, null);
    }

    private LlmCallResult invokeChatModelStream(
            String systemPrompt,
            List<ChatTurn> historyTurns,
            String userPrompt,
            StreamCallbacks callbacks,
            AtomicBoolean cancelled
    ) {
        String provider = appProperties.getLlm().getProvider() != null
                ? appProperties.getLlm().getProvider().trim().toLowerCase(Locale.ROOT)
                : "none";
        try {
            if ("ollama".equals(provider)) {
                return callbacks != null
                        ? callOllamaStream(systemPrompt, historyTurns, userPrompt, callbacks, cancelled)
                        : callOllama(systemPrompt, historyTurns, userPrompt);
            }
            LlmCallResult res;
            if ("gemini".equals(provider)) {
                res = callGemini(systemPrompt, historyTurns, userPrompt);
            } else if ("openai".equals(provider) || "groq".equals(provider) || "openai-compatible".equals(provider)) {
                res = callOpenAiCompatible(provider, systemPrompt, historyTurns, userPrompt);
            } else {
                return new LlmCallResult(false, null, "UNSUPPORTED_PROVIDER",
                        "Unsupported LLM_PROVIDER '" + provider + "'. Supported values: ollama, gemini, openai, groq, openai-compatible, none.");
            }
            if (callbacks != null && res.success() && res.text() != null && !(cancelled != null && cancelled.get())) {
                callbacks.onDelta(res.text());
            }
            return res;
        } catch (HttpTimeoutException ex) {
            return new LlmCallResult(false, null, "TIMEOUT",
                    "AI provider (" + provider + ") request timed out after " + getTimeoutSeconds() + "s. Please try again.");
        } catch (ConnectException ex) {
            return new LlmCallResult(false, null, "LOCAL_LLM_UNREACHABLE",
                    "Cannot connect to AI provider (" + provider + ") at " + appProperties.getLlm().getBaseUrl()
                            + ". Ensure Ollama is running and model '" + appProperties.getLlm().getModel() + "' is pulled.");
        } catch (IOException ex) {
            if (cancelled != null && cancelled.get()) {
                return new LlmCallResult(false, "", "CANCELLED", "Generation stopped by user.");
            }
            return new LlmCallResult(false, null, "PROVIDER_IO_ERROR",
                    "AI provider connection error (" + provider + "): " + ex.getMessage());
        } catch (Exception ex) {
            return new LlmCallResult(false, null, "PROVIDER_ERROR",
                    "AI provider error: " + ex.getMessage());
        }
    }

    private int getTimeoutSeconds() {
        return Math.max(30, appProperties.getLlm().getTimeoutSeconds());
    }

    private String resolveOllamaChatUrl() {
        String baseUrl = appProperties.getLlm().getBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "http://localhost:11434";
        }
        String trimmedBase = baseUrl.replaceAll("/+$", "");
        return trimmedBase.endsWith("/api/chat") ? trimmedBase : trimmedBase + "/api/chat";
    }

    private String resolveOllamaModel() {
        return (appProperties.getLlm().getModel() != null && !appProperties.getLlm().getModel().isBlank())
                ? appProperties.getLlm().getModel().trim()
                : "qwen3:4b";
    }

    private Map<String, Object> buildOllamaPayload(
            String model,
            boolean stream,
            String systemPrompt,
            List<ChatTurn> historyTurns,
            String userPrompt
    ) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        List<ChatTurn> recentTurns = trimHistoryForModel(historyTurns, 4, 380);
        for (ChatTurn turn : recentTurns) {
            String role = "ASSISTANT".equalsIgnoreCase(turn.role()) ? "assistant" : "user";
            messages.add(Map.of("role", role, "content", turn.content()));
        }
        messages.add(Map.of("role", "user", "content", userPrompt));

        Map<String, Object> options = new LinkedHashMap<>();
        options.put("temperature", appProperties.getLlm().getTemperature());
        options.put("num_ctx", Math.max(1024, appProperties.getLlm().getNumCtx()));
        options.put("num_predict", Math.max(512, appProperties.getLlm().getNumPredict()));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("stream", stream);
        // Do NOT pass think=false or /no_think for Qwen3: Ollama's native template isolates
        // reasoning inside message.thinking so message.content emits only the clean final answer.
        payload.put("keep_alive", "15m");
        payload.put("options", options);
        payload.put("messages", messages);
        return payload;
    }

    private LlmCallResult callOllama(String systemPrompt, List<ChatTurn> historyTurns, String userPrompt) throws Exception {
        String chatUrl = resolveOllamaChatUrl();
        String model = resolveOllamaModel();
        Map<String, Object> payload = buildOllamaPayload(model, false, systemPrompt, historyTurns, userPrompt);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                .uri(URI.create(chatUrl))
                .timeout(Duration.ofSeconds(getTimeoutSeconds()))
                .header("Content-Type", "application/json");
        if (appProperties.getLlm().getApiKey() != null && !appProperties.getLlm().getApiKey().isBlank()) {
            reqBuilder.header("Authorization", "Bearer " + appProperties.getLlm().getApiKey().trim());
        }

        HttpResponse<String> res = httpClient.send(
                reqBuilder.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload))).build(),
                HttpResponse.BodyHandlers.ofString()
        );
        if (res.statusCode() == 404) {
            return new LlmCallResult(false, null, "MODEL_NOT_FOUND",
                    "Ollama model '" + model + "' was not found. Run: ollama pull " + model);
        }
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            return new LlmCallResult(false, null, "PROVIDER_ERROR",
                    "Ollama returned HTTP " + res.statusCode() + ".");
        }

        JsonNode root = objectMapper.readTree(res.body());
        String rawContent = root.path("message").path("content").asText("");
        String cleanText = stripThinkingContent(rawContent);
        Integer evalTokens = root.has("eval_count") ? root.path("eval_count").asInt() : null;
        Long durationMs = root.has("total_duration") ? root.path("total_duration").asLong() / 1_000_000L : null;
        if (cleanText.isBlank()) {
            return new LlmCallResult(false, null, "EMPTY_RESPONSE",
                    "Ollama model '" + model + "' returned an empty final answer.", evalTokens, durationMs);
        }
        return new LlmCallResult(true, cleanText, null, null, evalTokens, durationMs);
    }

    private LlmCallResult callOllamaStream(
            String systemPrompt,
            List<ChatTurn> historyTurns,
            String userPrompt,
            StreamCallbacks callbacks,
            AtomicBoolean cancelled
    ) throws Exception {
        String chatUrl = resolveOllamaChatUrl();
        String model = resolveOllamaModel();
        Map<String, Object> payload = buildOllamaPayload(model, true, systemPrompt, historyTurns, userPrompt);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                .uri(URI.create(chatUrl))
                .timeout(Duration.ofSeconds(getTimeoutSeconds()))
                .header("Content-Type", "application/json");
        if (appProperties.getLlm().getApiKey() != null && !appProperties.getLlm().getApiKey().isBlank()) {
            reqBuilder.header("Authorization", "Bearer " + appProperties.getLlm().getApiKey().trim());
        }

        HttpResponse<InputStream> res = httpClient.send(
                reqBuilder.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload))).build(),
                HttpResponse.BodyHandlers.ofInputStream()
        );
        if (res.statusCode() == 404) {
            try (InputStream ignored = res.body()) {}
            return new LlmCallResult(false, null, "MODEL_NOT_FOUND",
                    "Ollama model '" + model + "' was not found. Run: ollama pull " + model);
        }
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            try (InputStream ignored = res.body()) {}
            return new LlmCallResult(false, null, "PROVIDER_ERROR",
                    "Ollama returned HTTP " + res.statusCode() + ".");
        }

        StringBuilder rawContent = new StringBuilder();
        long lastThinkingBeatMs = 0L;
        boolean answeringNotified = false;
        boolean insideThinkTag = false;
        StringBuilder pendingTagCheck = new StringBuilder();
        Integer evalTokens = null;
        Long durationMs = null;

        try (InputStream is = res.body();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (cancelled != null && cancelled.get()) {
                    return new LlmCallResult(false, stripThinkingContent(rawContent.toString()),
                            "CANCELLED", "Generation stopped by user.");
                }
                if (line.isBlank()) {
                    continue;
                }
                JsonNode chunk = objectMapper.readTree(line);
                JsonNode msg = chunk.path("message");
                String thinkingPiece = msg.path("thinking").asText("");
                if (!thinkingPiece.isEmpty() && !answeringNotified) {
                    long nowMs = System.currentTimeMillis();
                    if (lastThinkingBeatMs == 0L || (nowMs - lastThinkingBeatMs) >= 4000L) {
                        lastThinkingBeatMs = nowMs;
                        callbacks.onStage("thinking", "Reasoning...");
                    }
                }
                String piece = msg.path("content").asText("");
                if (!piece.isEmpty()) {
                    rawContent.append(piece);
                    String lowerPiece = piece.toLowerCase(Locale.ROOT);
                    if (lowerPiece.contains("<think>")) {
                        insideThinkTag = true;
                        continue;
                    }
                    if (insideThinkTag) {
                        if (lowerPiece.contains("</think>")) {
                            insideThinkTag = false;
                            int idx = lowerPiece.indexOf("</think>") + 8;
                            String tail = piece.substring(Math.min(idx, piece.length()));
                            if (!tail.isEmpty()) {
                                if (!answeringNotified) {
                                    answeringNotified = true;
                                    callbacks.onStage("streaming", "Generating answer...");
                                }
                                callbacks.onDelta(tail);
                            }
                        }
                        continue;
                    }
                    // Buffer tiny prefix only if it starts with '<' or whitespace before '</think>'
                    if (!answeringNotified) {
                        pendingTagCheck.append(piece);
                        String buf = pendingTagCheck.toString();
                        String bufLower = buf.toLowerCase(Locale.ROOT);
                        if (bufLower.contains("<think>")) {
                            insideThinkTag = true;
                            pendingTagCheck.setLength(0);
                            continue;
                        }
                        if (buf.startsWith("<") && buf.length() < 12) {
                            continue;
                        }
                        answeringNotified = true;
                        callbacks.onStage("streaming", "Generating answer...");
                        callbacks.onDelta(buf);
                        pendingTagCheck.setLength(0);
                    } else {
                        callbacks.onDelta(piece);
                    }
                }
                if (chunk.path("done").asBoolean(false)) {
                    if (chunk.has("eval_count")) {
                        evalTokens = chunk.path("eval_count").asInt();
                    }
                    if (chunk.has("total_duration")) {
                        durationMs = chunk.path("total_duration").asLong() / 1_000_000L;
                    }
                    break;
                }
            }
        }
        if (pendingTagCheck.length() > 0 && !(cancelled != null && cancelled.get())) {
            callbacks.onDelta(pendingTagCheck.toString());
        }

        String cleanText = stripThinkingContent(rawContent.toString());
        if (cleanText.isBlank()) {
            return new LlmCallResult(false, null, "EMPTY_RESPONSE",
                    "Ollama model '" + model + "' returned an empty final answer.", evalTokens, durationMs);
        }
        return new LlmCallResult(true, cleanText, null, null, evalTokens, durationMs);
    }

    /**
     * Removes any internal reasoning/thinking blocks (&lt;think&gt;...&lt;/think&gt;, orphan tags,
     * and leading scratchpad monologue paragraphs) so users always receive only clean final answers.
     */
    public static String stripThinkingContent(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String cleaned = Pattern.compile("(?is)<think>.*?</think>").matcher(raw).replaceAll("");
        Matcher orphanClose = Pattern.compile("(?is)^.*?</think>\\s*").matcher(cleaned);
        if (orphanClose.find()) {
            cleaned = orphanClose.replaceFirst("");
        }
        int orphanOpen = cleaned.toLowerCase(Locale.ROOT).indexOf("<think>");
        if (orphanOpen > 0) {
            cleaned = cleaned.substring(0, orphanOpen);
        } else if (orphanOpen == 0) {
            cleaned = cleaned.replaceFirst("(?is)^<think>", "");
        }
        cleaned = cleaned.replace("/no_think", "").trim();

        // Strip leading internal monologue paragraphs ONLY when real answer content follows
        String[] blocks = cleaned.split("\\r?\\n\\r?\\n");
        if (blocks.length > 1) {
            int firstReal = 0;
            while (firstReal < blocks.length - 1
                    && META_MONOLOGUE_START.matcher(blocks[firstReal].trim()).matches()) {
                firstReal++;
            }
            if (firstReal > 0) {
                cleaned = String.join("\n\n", Arrays.copyOfRange(blocks, firstReal, blocks.length)).trim();
            }
        }
        return cleaned;
    }

    private List<ChatTurn> trimHistoryForModel(List<ChatTurn> turns, int maxTurns, int maxCharsPerTurn) {
        if (turns == null || turns.isEmpty() || maxTurns <= 0) {
            return List.of();
        }
        int start = Math.max(0, turns.size() - maxTurns);
        List<ChatTurn> out = new ArrayList<>();
        for (int i = start; i < turns.size(); i++) {
            ChatTurn t = turns.get(i);
            if (t == null || t.content() == null) continue;
            String text = t.content().trim();
            if (text.length() > maxCharsPerTurn) {
                text = text.substring(0, maxCharsPerTurn) + "...";
            }
            out.add(new ChatTurn(t.role(), text));
        }
        return out;
    }

    private LlmCallResult callGemini(String systemPrompt, List<ChatTurn> historyTurns, String userPrompt) throws Exception {
        String model = appProperties.getLlm().getModel();
        String baseUrl = appProperties.getLlm().getBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
        }
        String url = baseUrl + "?key=" + appProperties.getLlm().getApiKey();

        List<Map<String, Object>> contents = new ArrayList<>();
        if (historyTurns != null) {
            for (ChatTurn turn : historyTurns) {
                String role = "ASSISTANT".equalsIgnoreCase(turn.role()) ? "model" : "user";
                contents.add(Map.of("role", role, "parts", List.of(Map.of("text", turn.content()))));
            }
        }
        contents.add(Map.of("role", "user", "parts", List.of(Map.of("text", userPrompt))));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))));
        payload.put("contents", contents);
        payload.put("generationConfig", Map.of("temperature", 0.3));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 401 || res.statusCode() == 403 || res.statusCode() == 400 && res.body().contains("API_KEY_INVALID")) {
            return new LlmCallResult(false, null, "INVALID_KEY",
                    "Gemini API rejected the configured LLM_API_KEY (HTTP " + res.statusCode() + ").");
        }
        if (res.statusCode() == 429) {
            return new LlmCallResult(false, null, "RATE_LIMIT",
                    "Gemini API rate limit exceeded (HTTP 429). Please wait and try again.");
        }
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            return new LlmCallResult(false, null, "PROVIDER_ERROR",
                    "Gemini API returned HTTP " + res.statusCode() + ".");
        }
        JsonNode root = objectMapper.readTree(res.body());
        String text = stripThinkingContent(
                root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText(""));
        if (text.isBlank()) {
            return new LlmCallResult(false, null, "EMPTY_RESPONSE", "AI provider returned an empty response.");
        }
        return new LlmCallResult(true, text, null, null);
    }

    private LlmCallResult callOpenAiCompatible(String provider, String systemPrompt, List<ChatTurn> historyTurns, String userPrompt) throws Exception {
        String baseUrl = appProperties.getLlm().getBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "groq".equals(provider)
                    ? "https://api.groq.com/openai/v1/chat/completions"
                    : "https://api.openai.com/v1/chat/completions";
        }

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        if (historyTurns != null) {
            for (ChatTurn turn : historyTurns) {
                String role = "ASSISTANT".equalsIgnoreCase(turn.role()) ? "assistant" : "user";
                messages.add(Map.of("role", role, "content", turn.content()));
            }
        }
        messages.add(Map.of("role", "user", "content", userPrompt));

        Map<String, Object> payload = Map.of(
                "model", appProperties.getLlm().getModel(),
                "temperature", 0.3,
                "messages", messages
        );

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + appProperties.getLlm().getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 401 || res.statusCode() == 403) {
            return new LlmCallResult(false, null, "INVALID_KEY",
                    "AI provider authentication failed (HTTP " + res.statusCode() + "). Verify LLM_API_KEY.");
        }
        if (res.statusCode() == 429) {
            return new LlmCallResult(false, null, "RATE_LIMIT",
                    "AI provider rate limit exceeded (HTTP 429). Please wait and try again.");
        }
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            return new LlmCallResult(false, null, "PROVIDER_ERROR",
                    "AI provider returned HTTP " + res.statusCode() + ".");
        }
        JsonNode root = objectMapper.readTree(res.body());
        String text = stripThinkingContent(
                root.path("choices").path(0).path("message").path("content").asText(""));
        if (text.isBlank()) {
            return new LlmCallResult(false, null, "EMPTY_RESPONSE", "AI provider returned an empty response.");
        }
        return new LlmCallResult(true, text, null, null);
    }

    public QuestionIntent classifyIntent(String query) {
        String q = query != null ? query.toLowerCase(Locale.ROOT) : "";
        if (q.contains("who can") || q.contains("eligib") || q.contains("criteria") || q.contains("qualify")
                || q.contains("income") || q.contains("marks") || q.contains("percentile")) {
            return QuestionIntent.ELIGIBILITY;
        }
        if (q.contains("how to apply") || q.contains("apply") || q.contains("procedure") || q.contains("step")
                || q.contains("portal") || q.contains("register")) {
            return QuestionIntent.APPLICATION_PROCESS;
        }
        if (q.contains("document") || q.contains("certificate") || q.contains("aadhaar") || q.contains("upload")) {
            return QuestionIntent.DOCUMENTS;
        }
        if (q.contains("amount") || q.contains("much") || q.contains("money") || q.contains("fee")
                || q.contains("rate") || q.contains("stipend") || q.contains("rupee")) {
            return QuestionIntent.AMOUNT_BENEFIT;
        }
        if (q.contains("deadline") || q.contains("last date") || q.contains("when") || q.contains("renew")) {
            return QuestionIntent.DEADLINE_RENEWAL;
        }
        return QuestionIntent.GENERAL;
    }

    private Set<String> getIntentTerms(QuestionIntent intent) {
        return switch (intent) {
            case ELIGIBILITY -> Set.of("eligible", "eligibility", "income", "percentile", "marks", "lakh", "category", "regular", "course", "age", "merit");
            case APPLICATION_PROCESS -> Set.of("apply", "portal", "online", "nsp", "register", "verify", "nodal", "institute", "submit");
            case DOCUMENTS -> Set.of("document", "certificate", "aadhaar", "income", "caste", "marksheet", "bank", "passbook", "bonafide");
            case AMOUNT_BENEFIT -> Set.of("rs", "₹", "annum", "month", "amount", "stipend", "assistance", "12,000", "20,000", "50,000", "dbt");
            case DEADLINE_RENEWAL -> Set.of("deadline", "date", "last", "renewal", "renew", "attendance", "75%", "50%", "annual", "year");
            case GENERAL -> Set.of();
        };
    }

    private String getIntentOpening(QuestionIntent intent) {
        return switch (intent) {
            case ELIGIBILITY -> "Based on the cited official guidelines, here are the eligibility conditions:";
            case APPLICATION_PROCESS -> "Here is how to apply according to the verified guidelines:";
            case DOCUMENTS -> "The cited scheme guidelines mention the following document and verification requirements:";
            case AMOUNT_BENEFIT -> "Here are the financial assistance / scholarship benefit details from the cited guidelines:";
            case DEADLINE_RENEWAL -> "Here are the timeline and renewal conditions found in the cited guidelines:";
            case GENERAL -> "Here is a clear summary based on the verified guidelines:";
        };
    }

    private String formatIntentLabel(QuestionIntent intent) {
        return switch (intent) {
            case ELIGIBILITY -> "eligibility";
            case APPLICATION_PROCESS -> "application process";
            case DOCUMENTS -> "required documents";
            case AMOUNT_BENEFIT -> "financial amount";
            case DEADLINE_RENEWAL -> "deadline/renewal";
            case GENERAL -> "requested";
        };
    }

    private String cleanPdfArtifacts(String text) {
        if (text == null) return "";
        return text
                .replaceAll("(?i)page\\s+\\d+\\s+of\\s+\\d+", "")
                .replaceAll("\\.{4,}\\s*\\d*", " ")
                .replaceAll("\\s*\\|\\s*", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String normalizeSentence(String raw) {
        String s = raw.replaceAll("^[\\d.\\-*•]+\\s*", "").trim();
        if (s.length() > 260) {
            int cut = s.lastIndexOf(',', 255);
            if (cut > 140) s = s.substring(0, cut) + ".";
            else s = s.substring(0, 255).trim() + "...";
        }
        return s;
    }

    private boolean isReadableSentence(String s) {
        if (s.length() < 28) return false;
        long letters = s.chars().filter(Character::isLetter).count();
        long digitsOrSymbols = s.length() - letters;
        return letters >= 18 && (double) letters / Math.max(1, s.length()) > 0.45 && digitsOrSymbols < s.length() * 0.65;
    }
}
