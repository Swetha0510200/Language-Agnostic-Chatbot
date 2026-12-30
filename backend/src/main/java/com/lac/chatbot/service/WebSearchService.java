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
import java.util.*;

/**
 * Configurable Web Search Service supporting Tavily, Serper (Google Search API),
 * and public Wikipedia reference fallback. Prioritizes official government and
 * educational domains (.gov.in, .edu, .ac.in, .nic.in, .gov, .org).
 * Never fabricates URLs or search results when credentials are missing or APIs fail.
 */
@Service
public class WebSearchService {

    private static final Logger log = LoggerFactory.getLogger(WebSearchService.class);

    public record WebSearchItem(
            String title,
            String url,
            String snippet,
            String domain,
            boolean officialSource
    ) {}

    public record WebSearchResponse(
            boolean success,
            boolean liveSearchConfigured,
            String providerUsed,
            List<WebSearchItem> results,
            String notice
    ) {}

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final TrustedExternalInfoService wikipediaFallbackService;
    private final HttpClient httpClient;

    public WebSearchService(
            AppProperties appProperties,
            ObjectMapper objectMapper,
            TrustedExternalInfoService wikipediaFallbackService
    ) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.wikipediaFallbackService = wikipediaFallbackService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .build();
    }

    public WebSearchResponse search(String query, String langCode, boolean allowPublicFallback) {
        String provider = appProperties.getSearch().getProvider() != null
                ? appProperties.getSearch().getProvider().trim().toLowerCase(Locale.ROOT)
                : "auto";

        if ("none".equals(provider)) {
            return new WebSearchResponse(false, false, "none", List.of(),
                    "Web search is disabled (SEARCH_PROVIDER=none).");
        }

        if (appProperties.getSearch().isLiveSearchConfigured()) {
            try {
                List<WebSearchItem> liveItems = switch (provider) {
                    case "tavily" -> callTavily(query);
                    case "serper" -> callSerper(query);
                    default -> List.of();
                };
                if (!liveItems.isEmpty()) {
                    List<WebSearchItem> ranked = rankOfficialFirst(liveItems);
                    return new WebSearchResponse(true, true, provider.toUpperCase(Locale.ROOT), ranked, null);
                }
                return new WebSearchResponse(false, true, provider.toUpperCase(Locale.ROOT), List.of(),
                        "Live web search returned no matching results for your query.");
            } catch (Exception ex) {
                log.warn("Configured web search ({}) failed: {}", provider, ex.getMessage());
                return new WebSearchResponse(false, true, provider.toUpperCase(Locale.ROOT), List.of(),
                        "Web search provider error: " + ex.getMessage());
            }
        }

        // Live search API key not configured
        if (!allowPublicFallback) {
            return new WebSearchResponse(false, false, "unconfigured", List.of(),
                    "Live web search API key is not configured (set SEARCH_PROVIDER=tavily or serper and SEARCH_API_KEY in .env).");
        }

        TrustedExternalInfoService.ExternalLookupResult wiki =
                wikipediaFallbackService.lookupPublicReference(query, langCode);
        if (wiki.found()) {
            WebSearchItem item = new WebSearchItem(
                    wiki.title(),
                    wiki.sourceUrl(),
                    wiki.summary(),
                    "wikipedia.org",
                    true
            );
            return new WebSearchResponse(true, false, "Wikipedia Reference (Not Live Web Search)", List.of(item),
                    "Live Search API key is not configured. Showing an encyclopedic summary from Wikipedia (for full real-time web search, set SEARCH_PROVIDER=tavily or serper and SEARCH_API_KEY in .env).");
        }

        return new WebSearchResponse(false, false, "unconfigured", List.of(),
                "Live web search API is not configured (set SEARCH_PROVIDER and SEARCH_API_KEY in .env to fetch real-time web results).");
    }

    private List<WebSearchItem> callTavily(String query) throws Exception {
        int maxResults = Math.max(1, Math.min(8, appProperties.getSearch().getMaxResults()));
        Map<String, Object> payload = Map.of(
                "api_key", appProperties.getSearch().getApiKey(),
                "query", query,
                "search_depth", "basic",
                "max_results", maxResults
        );
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://api.tavily.com/search"))
                .timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 401 || res.statusCode() == 403) {
            throw new IllegalStateException("Invalid SEARCH_API_KEY (HTTP " + res.statusCode() + ")");
        }
        if (res.statusCode() == 429) {
            throw new IllegalStateException("Search API rate limit exceeded (HTTP 429)");
        }
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("Tavily HTTP " + res.statusCode());
        }

        JsonNode results = objectMapper.readTree(res.body()).path("results");
        List<WebSearchItem> items = new ArrayList<>();
        if (results.isArray()) {
            for (JsonNode r : results) {
                String url = r.path("url").asText("");
                String title = r.path("title").asText(url);
                String content = r.path("content").asText("");
                if (!url.isBlank() && !content.isBlank()) {
                    String domain = extractDomain(url);
                    items.add(new WebSearchItem(title, url, content, domain, isOfficialDomain(domain)));
                }
            }
        }
        return items;
    }

    private List<WebSearchItem> callSerper(String query) throws Exception {
        int maxResults = Math.max(1, Math.min(8, appProperties.getSearch().getMaxResults()));
        Map<String, Object> payload = Map.of("q", query, "num", maxResults);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://google.serper.dev/search"))
                .timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json")
                .header("X-API-KEY", appProperties.getSearch().getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 401 || res.statusCode() == 403) {
            throw new IllegalStateException("Invalid SEARCH_API_KEY (HTTP " + res.statusCode() + ")");
        }
        if (res.statusCode() == 429) {
            throw new IllegalStateException("Search API rate limit exceeded (HTTP 429)");
        }
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("Serper HTTP " + res.statusCode());
        }

        JsonNode organic = objectMapper.readTree(res.body()).path("organic");
        List<WebSearchItem> items = new ArrayList<>();
        if (organic.isArray()) {
            for (JsonNode r : organic) {
                String url = r.path("link").asText("");
                String title = r.path("title").asText(url);
                String snippet = r.path("snippet").asText("");
                if (!url.isBlank() && !snippet.isBlank()) {
                    String domain = extractDomain(url);
                    items.add(new WebSearchItem(title, url, snippet, domain, isOfficialDomain(domain)));
                }
            }
        }
        return items;
    }

    private List<WebSearchItem> rankOfficialFirst(List<WebSearchItem> items) {
        return items.stream()
                .sorted((a, b) -> Boolean.compare(b.officialSource(), a.officialSource()))
                .toList();
    }

    private String extractDomain(String url) {
        try {
            String host = URI.create(url).getHost();
            return host != null ? host.toLowerCase(Locale.ROOT) : "";
        } catch (Exception ex) {
            return "";
        }
    }

    private boolean isOfficialDomain(String domain) {
        return domain.endsWith(".gov.in") || domain.endsWith(".nic.in")
                || domain.endsWith(".ac.in") || domain.endsWith(".edu")
                || domain.endsWith(".edu.in") || domain.endsWith(".gov")
                || domain.endsWith(".org");
    }
}
