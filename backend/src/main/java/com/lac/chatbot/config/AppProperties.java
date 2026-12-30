package com.lac.chatbot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private final Cors cors = new Cors();
    private final Jwt jwt = new Jwt();
    private final Admin admin = new Admin();
    private final Upload upload = new Upload();
    private final Bhashini bhashini = new Bhashini();
    private final Llm llm = new Llm();
    private final Search search = new Search();

    public Cors getCors() { return cors; }
    public Jwt getJwt() { return jwt; }
    public Admin getAdmin() { return admin; }
    public Upload getUpload() { return upload; }
    public Bhashini getBhashini() { return bhashini; }
    public Llm getLlm() { return llm; }
    public Search getSearch() { return search; }

    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:5173", "http://localhost:3000"));
        public List<String> getAllowedOrigins() { return allowedOrigins; }
        public void setAllowedOrigins(List<String> allowedOrigins) { this.allowedOrigins = allowedOrigins; }
    }

    public static class Jwt {
        private String secret;
        private long expirationMs = 86400000L;
        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public long getExpirationMs() { return expirationMs; }
        public void setExpirationMs(long expirationMs) { this.expirationMs = expirationMs; }
    }

    public static class Admin {
        private String email;
        private String password;
        private String name;
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    public static class Upload {
        private String dir = "./uploads";
        public String getDir() { return dir; }
        public void setDir(String dir) { this.dir = dir; }
    }

    public static class Bhashini {
        private String userId = "";
        private String apiKey = "";
        private String pipelineId = "64392f96daac500b55c543cd";
        private String authUrl = "https://meity-auth.ulcacontrib.org/ulca/apis/v0/model/getModelsPipeline";
        private String inferenceUrl = "https://dhruva-api.bhashini.gov.in/services/inference/pipeline";

        public boolean isConfigured() {
            return userId != null && !userId.isBlank() && apiKey != null && !apiKey.isBlank();
        }

        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getPipelineId() { return pipelineId; }
        public void setPipelineId(String pipelineId) { this.pipelineId = pipelineId; }
        public String getAuthUrl() { return authUrl; }
        public void setAuthUrl(String authUrl) { this.authUrl = authUrl; }
        public String getInferenceUrl() { return inferenceUrl; }
        public void setInferenceUrl(String inferenceUrl) { this.inferenceUrl = inferenceUrl; }
    }

    public static class Llm {
        private String provider = "ollama";
        private String apiKey = "";
        private String model = "qwen3:4b";
        private String visionModel = "";
        private String baseUrl = "http://localhost:11434";
        private int timeoutSeconds = 240;
        private int numCtx = 2048;
        private int numPredict = 2048;
        private double temperature = 0.25;

        public boolean isConfigured() {
            if (provider == null || provider.isBlank() || "none".equalsIgnoreCase(provider.trim())) {
                return false;
            }
            if ("ollama".equalsIgnoreCase(provider.trim())) {
                return baseUrl != null && !baseUrl.isBlank() && model != null && !model.isBlank();
            }
            return apiKey != null && !apiKey.isBlank();
        }

        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public String getVisionModel() { return visionModel; }
        public void setVisionModel(String visionModel) { this.visionModel = visionModel; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public int getTimeoutSeconds() { return timeoutSeconds; }
        public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
        public int getNumCtx() { return numCtx; }
        public void setNumCtx(int numCtx) { this.numCtx = numCtx; }
        public int getNumPredict() { return numPredict; }
        public void setNumPredict(int numPredict) { this.numPredict = numPredict; }
        public double getTemperature() { return temperature; }
        public void setTemperature(double temperature) { this.temperature = temperature; }
    }

    public static class Search {
        private String provider = "auto"; // auto | tavily | serper | wikipedia | none
        private String apiKey = "";
        private int maxResults = 5;

        public boolean isLiveSearchConfigured() {
            return provider != null
                    && ("tavily".equalsIgnoreCase(provider.trim()) || "serper".equalsIgnoreCase(provider.trim()))
                    && apiKey != null && !apiKey.isBlank();
        }

        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public int getMaxResults() { return maxResults; }
        public void setMaxResults(int maxResults) { this.maxResults = maxResults; }
    }
}
