package com.lac.chatbot.service;

import com.fasterxml.jackson.core.type.TypeReference;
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
import java.util.*;
import java.util.regex.Pattern;

/**
 * Generates and compares semantic vector embeddings for document chunks and queries.
 * Uses configured Gemini/OpenAI embedding APIs when available, and falls back to a
 * deterministic 128-dimensional multilingual concept + character n-gram semantic vector
 * so semantic similarity and stored MySQL embeddings work without paid APIs.
 */
@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);
    private static final int LOCAL_DIMS = 128;
    private static final Pattern TOKEN_SPLIT = Pattern.compile("[\\s,?!.;:\"'()\\[\\]{}/\\\\]+");

    // Cross-lingual semantic concept buckets (English, Tamil, Hindi, Telugu, Malayalam, romanized)
    private static final List<List<String>> CONCEPT_CLUSTERS = List.of(
            List.of("scholarship", "fellowship", "stipend", "grant", "aid", "yojana", "csss", "pragati", "saksham", "swanath", "உதவித்தொகை", "छात्रवृत्ति", "ఉపకార", "സ്കോളർഷിപ്പ്"),
            List.of("eligible", "eligibility", "criteria", "qualify", "qualification", "merit", "percentile", "தகுதி", "पात्रता", "అర్హత", "യോഗ്യത", "kedaikum", "kidaikum"),
            List.of("apply", "application", "register", "registration", "submit", "online", "portal", "nsp", "விண்ணப்பம்", "விண்ணப்பிக்க", "आवेदन", "దరఖాస్తు", "അപേക്ഷ", "pannanum", "cheyali", "cheyyam"),
            List.of("document", "documents", "certificate", "marksheet", "aadhaar", "income", "caste", "domicile", "bonafide", "ஆவணங்கள்", "சான்றிதழ்", "दस्तावेज़", "प्रमाणपत्र", "పత్రాలు", "രേഖകൾ", "docs"),
            List.of("fee", "fees", "tuition", "amount", "rupees", "rs", "inr", "financial", "assistance", "disbursement", "dbt", "கட்டணம்", "தொகை", "शुल्क", "राशि", "ఫీజు", "ఫീസ്", "evlo"),
            List.of("deadline", "last", "date", "dates", "schedule", "closing", "timeline", "when", "கடைசி", "தேதி", "अंतिम", "तिथि", "తేదీ", "തീയതി", "kab", "eppudu", "eppol"),
            List.of("renewal", "renew", "continue", "continuation", "attendance", "promote", "புதுப்பித்தல்", "नवीनीकरण", "పునరుద్ధరణ", "പുതുക്കൽ"),
            List.of("girl", "girls", "women", "female", "single", "mahila", "பெண்கள்", "மகளிர்", "महिला", "बालिका", "బాలికలు", "പെൺകുട്ടികൾ"),
            List.of("sc", "st", "obc", "ews", "minority", "reserved", "category", "pwd", "disability", "disabled", "दिव्यांग", "மாற்றுத்திறனாளி"),
            List.of("undergraduate", "postgraduate", "phd", "degree", "diploma", "engineering", "technical", "medical", "college", "university", "ugc", "aicte", "கல்லூரி", "பல்கலைக்கழகம்", "महाविद्यालय", "विश्वविद्यालय"),
            List.of("parent", "family", "income", "annual", "ceiling", "limit", "lakh", "parents", "வருமானம்", "आय", "ఆదాయం", "വരുമാനം"),
            List.of("bank", "account", "ifsc", "pfms", "payment", "credited", "transfer", "வங்கி", "बैंक", "బ్యాంకు", "ബാങ്ക്"),
            List.of("verification", "verify", "nodal", "officer", "institute", "state", "approval", "சரிபார்ப்பு", "सत्यापन", "ధృవీకరణ", "പരിശോധന"),
            List.of("orphan", "covid", "martyr", "armed", "forces", "ward", "parents", "parents_died"),
            List.of("education", "school", "higher", "nep", "usha", "vidyanjali", "teacher", "learning", "கல்வி", "शिक्षा", "విద్య", "വിദ്യാഭ്യാസം"),
            List.of("hostel", "maintenance", "books", "equipment", "allowance", "contingency", "hra")
    );

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public EmbeddingService(AppProperties appProperties, ObjectMapper objectMapper) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    }

    public float[] embed(String text) {
        if (text == null || text.isBlank()) {
            return new float[LOCAL_DIMS];
        }
        if (appProperties.getLlm().isConfigured()) {
            try {
                float[] external = callExternalEmbedding(text);
                if (external != null && external.length > 0) {
                    return external;
                }
            } catch (Exception ex) {
                log.debug("External embedding unavailable, using local semantic vector: {}", ex.getMessage());
            }
        }
        return computeLocalSemanticEmbedding(text);
    }

    public float[] computeLocalSemanticEmbedding(String text) {
        float[] vec = new float[LOCAL_DIMS];
        String lower = text.toLowerCase(Locale.ROOT);
        String[] tokens = TOKEN_SPLIT.split(lower);

        // 1. Semantic concept dimensions (first 32 dims weighted strongly for cross-lingual intent)
        for (int c = 0; c < CONCEPT_CLUSTERS.size(); c++) {
            List<String> keywords = CONCEPT_CLUSTERS.get(c);
            float hits = 0f;
            for (String kw : keywords) {
                if (lower.contains(kw)) {
                    hits += 1.0f;
                }
            }
            if (hits > 0f) {
                int idxA = (c * 2) % 32;
                int idxB = (c * 2 + 1) % 32;
                vec[idxA] += (float) (1.6 * Math.log1p(hits));
                vec[idxB] += 0.9f;
            }
        }

        // 2. Token + character trigram hashed projections (dims 32..127)
        for (String tok : tokens) {
            if (tok.length() < 2) continue;
            int h = Math.abs(tok.hashCode());
            int bucket = 32 + (h % (LOCAL_DIMS - 32));
            vec[bucket] += 1.0f;

            if (tok.length() >= 4) {
                for (int i = 0; i <= tok.length() - 3; i++) {
                    String tri = tok.substring(i, i + 3);
                    int tb = 32 + (Math.abs(tri.hashCode()) % (LOCAL_DIMS - 32));
                    vec[tb] += 0.35f;
                }
            }
        }

        return normalize(vec);
    }

    public double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0.0 || normB == 0.0) return 0.0;
        return Math.max(0.0, Math.min(1.0, dot / (Math.sqrt(normA) * Math.sqrt(normB))));
    }

    public String serialize(float[] vec) {
        try {
            return objectMapper.writeValueAsString(vec);
        } catch (Exception ex) {
            return null;
        }
    }

    public float[] deserialize(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return null;
        }
    }

    private float[] callExternalEmbedding(String text) throws Exception {
        String provider = appProperties.getLlm().getProvider().trim().toLowerCase(Locale.ROOT);
        String clipped = text.length() > 2500 ? text.substring(0, 2500) : text;
        if ("gemini".equals(provider)) {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/text-embedding-004:embedContent?key="
                    + appProperties.getLlm().getApiKey();
            Map<String, Object> body = Map.of(
                    "model", "models/text-embedding-004",
                    "content", Map.of("parts", List.of(Map.of("text", clipped)))
            );
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                JsonNode values = objectMapper.readTree(res.body()).path("embedding").path("values");
                if (values.isArray() && !values.isEmpty()) {
                    float[] arr = new float[values.size()];
                    for (int i = 0; i < values.size(); i++) arr[i] = (float) values.get(i).asDouble();
                    return normalize(arr);
                }
            }
        }
        return null;
    }

    private float[] normalize(float[] vec) {
        double sumSq = 0.0;
        for (float v : vec) sumSq += v * v;
        if (sumSq == 0.0) return vec;
        float inv = (float) (1.0 / Math.sqrt(sumSq));
        for (int i = 0; i < vec.length; i++) vec[i] *= inv;
        return vec;
    }
}
