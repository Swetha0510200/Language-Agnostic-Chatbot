package com.lac.chatbot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lac.chatbot.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Integrates with Government of India's BHASHINI ULCA / Dhruva Pipeline APIs
 * for Neural Machine Translation (NMT), Automatic Speech Recognition (ASR),
 * and Text-to-Speech (TTS), with pipeline endpoint caching and strict timeouts.
 *
 * When BHASHINI_USER_ID and BHASHINI_API_KEY are not configured, all methods
 * return configured=false cleanly without fabricating external API responses.
 */
@Service
public class BhashiniService {

    private static final Logger log = LoggerFactory.getLogger(BhashiniService.class);

    public record BhashiniResult(boolean success, boolean configured, String output, String errorMessage) {}
    private record CachedPipeline(String serviceId, String callbackUrl, String authName, String authValue, Instant expiresAt) {}

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Map<String, CachedPipeline> pipelineCache = new ConcurrentHashMap<>();

    public BhashiniService(AppProperties appProperties, ObjectMapper objectMapper) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public boolean isConfigured() {
        return appProperties.getBhashini().isConfigured();
    }

    public BhashiniResult translate(String text, String sourceLang, String targetLang) {
        if (!isConfigured()) {
            return new BhashiniResult(false, false, null,
                    "BHASHINI API credentials are not configured (set BHASHINI_USER_ID and BHASHINI_API_KEY).");
        }
        if (text == null || text.isBlank() || sourceLang.equalsIgnoreCase(targetLang)) {
            return new BhashiniResult(true, true, text, null);
        }

        try {
            String cacheKey = "translation:" + sourceLang + "->" + targetLang;
            CachedPipeline pipeline = getOrFetchPipeline(cacheKey, Map.of(
                    "pipelineTasks", List.of(Map.of(
                            "taskType", "translation",
                            "config", Map.of("language", Map.of(
                                    "sourceLanguage", sourceLang,
                                    "targetLanguage", targetLang
                            ))
                    )),
                    "pipelineRequestConfig", Map.of("pipelineId", appProperties.getBhashini().getPipelineId())
            ), "translation");

            Map<String, Object> computePayload = Map.of(
                    "pipelineTasks", List.of(Map.of(
                            "taskType", "translation",
                            "config", Map.of(
                                    "language", Map.of("sourceLanguage", sourceLang, "targetLanguage", targetLang),
                                    "serviceId", pipeline.serviceId()
                            )
                    )),
                    "inputData", Map.of("input", List.of(Map.of("source", text)))
            );

            JsonNode computeResponse = callInference(pipeline, computePayload);
            String translated = computeResponse.path("pipelineResponse").path(0).path("output").path(0).path("target").asText("");
            if (translated.isBlank()) {
                return new BhashiniResult(false, true, null, "BHASHINI translation returned an empty response.");
            }
            return new BhashiniResult(true, true, translated, null);
        } catch (Exception ex) {
            log.warn("BHASHINI translation failed ({} -> {}): {}", sourceLang, targetLang, ex.getMessage());
            return new BhashiniResult(false, true, null, "BHASHINI translation error: " + ex.getMessage());
        }
    }

    public BhashiniResult transcribe(String audioBase64, String sourceLang, String audioFormat) {
        if (!isConfigured()) {
            return new BhashiniResult(false, false, null,
                    "BHASHINI ASR is not configured. Using browser Web Speech Recognition where supported.");
        }
        try {
            String cacheKey = "asr:" + sourceLang;
            CachedPipeline pipeline = getOrFetchPipeline(cacheKey, Map.of(
                    "pipelineTasks", List.of(Map.of(
                            "taskType", "asr",
                            "config", Map.of("language", Map.of("sourceLanguage", sourceLang))
                    )),
                    "pipelineRequestConfig", Map.of("pipelineId", appProperties.getBhashini().getPipelineId())
            ), "asr");

            Map<String, Object> computePayload = Map.of(
                    "pipelineTasks", List.of(Map.of(
                            "taskType", "asr",
                            "config", Map.of(
                                    "language", Map.of("sourceLanguage", sourceLang),
                                    "serviceId", pipeline.serviceId(),
                                    "audioFormat", audioFormat != null && !audioFormat.isBlank() ? audioFormat : "wav",
                                    "samplingRate", 16000
                            )
                    )),
                    "inputData", Map.of("audio", List.of(Map.of("audioContent", audioBase64)))
            );

            JsonNode computeResponse = callInference(pipeline, computePayload);
            String transcript = computeResponse.path("pipelineResponse").path(0).path("output").path(0).path("source").asText("");
            if (transcript.isBlank()) {
                return new BhashiniResult(false, true, null, "BHASHINI ASR returned an empty transcript.");
            }
            return new BhashiniResult(true, true, transcript, null);
        } catch (Exception ex) {
            log.warn("BHASHINI ASR failed: {}", ex.getMessage());
            return new BhashiniResult(false, true, null, "BHASHINI ASR error: " + ex.getMessage());
        }
    }

    public BhashiniResult synthesize(String text, String sourceLang, String gender) {
        if (!isConfigured()) {
            return new BhashiniResult(false, false, null,
                    "BHASHINI TTS is not configured. Using browser SpeechSynthesis where supported.");
        }
        try {
            String cacheKey = "tts:" + sourceLang;
            CachedPipeline pipeline = getOrFetchPipeline(cacheKey, Map.of(
                    "pipelineTasks", List.of(Map.of(
                            "taskType", "tts",
                            "config", Map.of("language", Map.of("sourceLanguage", sourceLang))
                    )),
                    "pipelineRequestConfig", Map.of("pipelineId", appProperties.getBhashini().getPipelineId())
            ), "tts");

            Map<String, Object> computePayload = Map.of(
                    "pipelineTasks", List.of(Map.of(
                            "taskType", "tts",
                            "config", Map.of(
                                    "language", Map.of("sourceLanguage", sourceLang),
                                    "serviceId", pipeline.serviceId(),
                                    "gender", gender != null && !gender.isBlank() ? gender : "female"
                            )
                    )),
                    "inputData", Map.of("input", List.of(Map.of("source", text)))
            );

            JsonNode computeResponse = callInference(pipeline, computePayload);
            String audioContent = computeResponse.path("pipelineResponse").path(0).path("audio").path(0).path("audioContent").asText("");
            if (audioContent.isBlank()) {
                return new BhashiniResult(false, true, null, "BHASHINI TTS returned empty audio.");
            }
            return new BhashiniResult(true, true, audioContent, null);
        } catch (Exception ex) {
            log.warn("BHASHINI TTS failed: {}", ex.getMessage());
            return new BhashiniResult(false, true, null, "BHASHINI TTS error: " + ex.getMessage());
        }
    }

    private CachedPipeline getOrFetchPipeline(String cacheKey, Map<String, Object> configPayload, String taskType) throws Exception {
        CachedPipeline cached = pipelineCache.get(cacheKey);
        if (cached != null && Instant.now().isBefore(cached.expiresAt())) {
            return cached;
        }
        JsonNode root = callPipelineConfig(configPayload);
        CachedPipeline fresh = new CachedPipeline(
                extractServiceId(root, taskType),
                extractCallbackUrl(root),
                extractAuthName(root),
                extractAuthValue(root),
                Instant.now().plusSeconds(1800)
        );
        pipelineCache.put(cacheKey, fresh);
        return fresh;
    }

    private JsonNode callPipelineConfig(Map<String, Object> payload) throws Exception {
        String body = objectMapper.writeValueAsString(payload);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(appProperties.getBhashini().getAuthUrl()))
                .timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json")
                .header("userID", appProperties.getBhashini().getUserId())
                .header("ulcaApiKey", appProperties.getBhashini().getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("ULCA config HTTP " + res.statusCode());
        }
        return objectMapper.readTree(res.body());
    }

    private JsonNode callInference(CachedPipeline pipeline, Map<String, Object> payload) throws Exception {
        String url = (pipeline.callbackUrl() == null || pipeline.callbackUrl().isBlank())
                ? appProperties.getBhashini().getInferenceUrl()
                : pipeline.callbackUrl();
        String body = objectMapper.writeValueAsString(payload);
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (pipeline.authName() != null && !pipeline.authName().isBlank()
                && pipeline.authValue() != null && !pipeline.authValue().isBlank()) {
            builder.header(pipeline.authName(), pipeline.authValue());
        }
        HttpResponse<String> res = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("Dhruva inference HTTP " + res.statusCode());
        }
        return objectMapper.readTree(res.body());
    }

    private String extractServiceId(JsonNode root, String taskType) {
        JsonNode configs = root.path("pipelineResponseConfig");
        if (configs.isArray()) {
            for (JsonNode item : configs) {
                if (taskType.equalsIgnoreCase(item.path("taskType").asText())) {
                    return item.path("config").path(0).path("serviceId").asText("");
                }
            }
        }
        return "";
    }

    private String extractCallbackUrl(JsonNode root) {
        return root.path("pipelineInferenceAPIEndPoint").path("callbackUrl").asText("");
    }

    private String extractAuthName(JsonNode root) {
        return root.path("pipelineInferenceAPIEndPoint").path("inferenceApiKey").path("name").asText("");
    }

    private String extractAuthValue(JsonNode root) {
        return root.path("pipelineInferenceAPIEndPoint").path("inferenceApiKey").path("value").asText("");
    }
}
