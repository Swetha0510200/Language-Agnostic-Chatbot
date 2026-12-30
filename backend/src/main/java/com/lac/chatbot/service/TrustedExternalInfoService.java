package com.lac.chatbot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Source B: Trusted External Public Information API lookup.
 * Queries the public Wikipedia REST / OpenSearch API with strict timeouts when
 * local verified PDFs do not cover a topic. Never fabricates results when offline.
 */
@Service
public class TrustedExternalInfoService {

    private static final Logger log = LoggerFactory.getLogger(TrustedExternalInfoService.class);

    public record ExternalLookupResult(
            boolean found,
            String title,
            String summary,
            String sourceName,
            String sourceUrl
    ) {}

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public TrustedExternalInfoService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public ExternalLookupResult lookupPublicReference(String query, String langCode) {
        if (query == null || query.isBlank()) {
            return new ExternalLookupResult(false, null, null, null, null);
        }
        String cleanQuery = query.replaceAll("[?!.]+", " ").trim();
        if (cleanQuery.length() < 3) {
            return new ExternalLookupResult(false, null, null, null, null);
        }

        // First search Wikipedia OpenSearch for exact page title
        String wikiLang = Set.of("ta", "hi", "te", "ml", "en").contains(langCode) ? langCode : "en";
        ExternalLookupResult hit = queryWiki(cleanQuery, wikiLang);
        if (!hit.found() && !"en".equals(wikiLang)) {
            hit = queryWiki(cleanQuery, "en");
        }
        return hit;
    }

    private ExternalLookupResult queryWiki(String cleanQuery, String wikiLang) {
        try {
            String encoded = URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8);
            String searchUrl = "https://" + wikiLang + ".wikipedia.org/w/api.php?action=opensearch&limit=1&namespace=0&format=json&search=" + encoded;
            HttpRequest searchReq = HttpRequest.newBuilder()
                    .uri(URI.create(searchUrl))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "LanguageAgnosticChatbot/1.0 (Academic Project)")
                    .GET()
                    .build();
            HttpResponse<String> searchRes = httpClient.send(searchReq, HttpResponse.BodyHandlers.ofString());
            if (searchRes.statusCode() != 200) {
                return new ExternalLookupResult(false, null, null, null, null);
            }
            JsonNode root = objectMapper.readTree(searchRes.body());
            JsonNode titles = root.path(1);
            if (!titles.isArray() || titles.isEmpty()) {
                return new ExternalLookupResult(false, null, null, null, null);
            }
            String pageTitle = titles.get(0).asText("");
            if (pageTitle.isBlank()) {
                return new ExternalLookupResult(false, null, null, null, null);
            }

            String summaryUrl = "https://" + wikiLang + ".wikipedia.org/api/rest_v1/page/summary/"
                    + URLEncoder.encode(pageTitle.replace(" ", "_"), StandardCharsets.UTF_8);
            HttpRequest sumReq = HttpRequest.newBuilder()
                    .uri(URI.create(summaryUrl))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "LanguageAgnosticChatbot/1.0 (Academic Project)")
                    .GET()
                    .build();
            HttpResponse<String> sumRes = httpClient.send(sumReq, HttpResponse.BodyHandlers.ofString());
            if (sumRes.statusCode() != 200) {
                return new ExternalLookupResult(false, null, null, null, null);
            }
            JsonNode sumNode = objectMapper.readTree(sumRes.body());
            String extract = sumNode.path("extract").asText("");
            String canonicalUrl = sumNode.path("content_urls").path("desktop").path("page").asText("");
            if (extract.isBlank()) {
                return new ExternalLookupResult(false, null, null, null, null);
            }
            return new ExternalLookupResult(
                    true,
                    sumNode.path("title").asText(pageTitle),
                    extract,
                    "Wikipedia Public Reference (" + wikiLang.toUpperCase(Locale.ROOT) + ")",
                    canonicalUrl
            );
        } catch (Exception ex) {
            log.debug("External public reference lookup skipped/unavailable: {}", ex.getMessage());
            return new ExternalLookupResult(false, null, null, null, null);
        }
    }
}
