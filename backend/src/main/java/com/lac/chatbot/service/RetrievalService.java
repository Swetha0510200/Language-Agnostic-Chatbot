package com.lac.chatbot.service;

import com.lac.chatbot.entity.DocumentChunk;
import com.lac.chatbot.entity.FaqEntry;
import com.lac.chatbot.entity.KnowledgeDocument;
import com.lac.chatbot.repository.DocumentChunkRepository;
import com.lac.chatbot.repository.FaqEntryRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Hybrid semantic + lexical RAG retriever.
 * Combines stored vector embedding cosine similarity (reused from MySQL)
 * with BM25/IDF token overlap, bigram bonus, and query caching.
 */
@Service
public class RetrievalService {

    public record RetrievedItem(
            String sourceType, // DOCUMENT or FAQ
            Long documentId,
            String title,
            String fileName,
            Integer pageNumber,
            String sectionHeading,
            String sourceOrganization,
            String sourceUrl,
            String languageCode,
            String content,
            String simplifiedContent,
            double score,
            boolean verified
    ) {}

    private static final Pattern SPLIT_PATTERN = Pattern.compile("[\\s,?!.;:\"'()\\[\\]{}/\\\\]+");
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "is", "are", "was", "were", "what", "which", "who", "whom", "where",
            "when", "why", "how", "can", "could", "should", "would", "will", "shall",
            "for", "from", "with", "that", "this", "these", "those", "have", "has",
            "had", "and", "or", "not", "but", "about", "into", "please", "tell", "me",
            "explain", "give", "details", "know", "want", "need", "a", "an", "in", "on", "to", "of"
    );

    private final DocumentChunkRepository chunkRepository;
    private final FaqEntryRepository faqEntryRepository;
    private final EmbeddingService embeddingService;
    private final QueryCacheService queryCacheService;

    public RetrievalService(
            DocumentChunkRepository chunkRepository,
            FaqEntryRepository faqEntryRepository,
            EmbeddingService embeddingService,
            QueryCacheService queryCacheService
    ) {
        this.chunkRepository = chunkRepository;
        this.faqEntryRepository = faqEntryRepository;
        this.embeddingService = embeddingService;
        this.queryCacheService = queryCacheService;
    }

    @SuppressWarnings("unchecked")
    public List<RetrievedItem> retrieve(String searchQuery, int topK) {
        String cacheKey = "rag:" + searchQuery.toLowerCase(Locale.ROOT).trim() + ":" + topK;
        Optional<List> cached = queryCacheService.get(cacheKey, List.class);
        if (cached.isPresent()) {
            return (List<RetrievedItem>) cached.get();
        }

        List<String> queryTokens = tokenize(searchQuery);
        if (queryTokens.isEmpty()) {
            return List.of();
        }

        float[] queryVector = embeddingService.embed(searchQuery);

        List<DocumentChunk> chunks = chunkRepository.findAllVerifiedReadyChunks(
                KnowledgeDocument.DocumentStatus.INDEXED);
        List<FaqEntry> faqs = faqEntryRepository.findByActiveTrueAndVerifiedTrueOrderByUpdatedAtDesc();

        Map<String, Integer> docFreq = new HashMap<>();
        int totalDocs = Math.max(1, chunks.size() + faqs.size());
        for (DocumentChunk c : chunks) {
            Set<String> unique = new HashSet<>(tokenize(c.getContent() + " " + c.getDocument().getTitle()));
            unique.forEach(t -> docFreq.merge(t, 1, Integer::sum));
        }
        for (FaqEntry f : faqs) {
            Set<String> unique = new HashSet<>(tokenize(f.getQuestion() + " " + f.getAnswer()));
            unique.forEach(t -> docFreq.merge(t, 1, Integer::sum));
        }

        List<RetrievedItem> scored = new ArrayList<>();
        String normalizedQuery = searchQuery.toLowerCase(Locale.ROOT).trim();

        for (DocumentChunk chunk : chunks) {
            KnowledgeDocument doc = chunk.getDocument();
            String searchable = (doc.getTitle() + " " + (chunk.getSectionHeading() != null ? chunk.getSectionHeading() : "")
                    + " " + chunk.getContent() + " " + (chunk.getKeywords() != null ? chunk.getKeywords() : "")).toLowerCase(Locale.ROOT);
            double lexicalScore = computeLexicalScore(queryTokens, normalizedQuery, searchable, docFreq, totalDocs);

            float[] chunkVec = embeddingService.deserialize(chunk.getEmbeddingJson());
            if (chunkVec == null) {
                chunkVec = embeddingService.computeLocalSemanticEmbedding(doc.getTitle() + " " + chunk.getContent());
            }
            double semanticScore = embeddingService.cosineSimilarity(queryVector, chunkVec);
            double hybridScore = lexicalScore * 0.62 + semanticScore * 0.38;
            if (doc.isVerified()) {
                hybridScore = Math.min(0.99, hybridScore * 1.05);
            }
            if (normalizedQuery.contains("renew") && searchable.contains("renew")) {
                hybridScore = Math.min(0.99, hybridScore + 0.08);
            } else if ((normalizedQuery.contains("fresh") || normalizedQuery.contains("new application"))
                    && (searchable.contains("fresh") || searchable.contains("new scholarship"))) {
                hybridScore = Math.min(0.99, hybridScore + 0.08);
            }
            if ((normalizedQuery.contains("amount") || normalizedQuery.contains("year") || normalizedQuery.contains("rate") || normalizedQuery.contains("rupee"))
                    && (searchable.contains("12,000") || searchable.contains("20,000") || searchable.contains("rate of scholarship") || searchable.contains("per annum"))) {
                hybridScore = Math.min(0.99, hybridScore + 0.14);
                if (searchable.contains("graduation level") || searchable.contains("postgraduation") || searchable.contains("12,000")) {
                    hybridScore = Math.min(0.99, hybridScore + 0.08);
                }
            }
            if ((normalizedQuery.contains("eligib") || normalizedQuery.contains("criteria") || normalizedQuery.contains("who can"))
                    && (searchable.contains("80th") || searchable.contains("percentile") || searchable.contains("4.5 lakh") || searchable.contains("family income"))) {
                hybridScore = Math.min(0.99, hybridScore + 0.12);
            }
            String trimmedContent = chunk.getContent() != null ? chunk.getContent().trim() : "";
            if (!trimmedContent.isEmpty() && Character.isLowerCase(trimmedContent.charAt(0))) {
                hybridScore = Math.max(0.0, hybridScore - 0.05);
            }

            if (hybridScore > 0.18 && lexicalScore >= 0.14) {
                scored.add(new RetrievedItem(
                        "DOCUMENT",
                        doc.getId(),
                        doc.getTitle(),
                        doc.getFileName(),
                        chunk.getPageNumber(),
                        chunk.getSectionHeading(),
                        doc.getSourceOrganization(),
                        doc.getSourceUrl(),
                        chunk.getLanguageCode(),
                        chunk.getContent(),
                        chunk.getSimplifiedContent(),
                        roundScore(hybridScore),
                        doc.isVerified()
                ));
            }
        }

        for (FaqEntry faq : faqs) {
            String searchable = (faq.getQuestion() + " " + faq.getAnswer() + " " + faq.getCategory()).toLowerCase(Locale.ROOT);
            double lexicalScore = computeLexicalScore(queryTokens, normalizedQuery, searchable, docFreq, totalDocs);
            float[] faqVec = embeddingService.computeLocalSemanticEmbedding(searchable);
            double semanticScore = embeddingService.cosineSimilarity(queryVector, faqVec);
            double hybridScore = lexicalScore * 0.65 + semanticScore * 0.35;

            if (hybridScore > 0.18 && lexicalScore >= 0.14) {
                scored.add(new RetrievedItem(
                        "FAQ",
                        faq.getId(),
                        "FAQ: " + truncate(faq.getQuestion(), 80),
                        "Verified FAQ #" + faq.getId(),
                        1,
                        faq.getCategory(),
                        faq.getSourceName(),
                        faq.getSourceUrl(),
                        faq.getLanguageCode(),
                        faq.getAnswer(),
                        faq.getAnswer(),
                        roundScore(hybridScore),
                        faq.isVerified()
                ));
            }
        }

        scored.sort((a, b) -> Double.compare(b.score(), a.score()));
        List<RetrievedItem> deduplicated = new ArrayList<>();
        Map<String, Integer> docPageCounts = new HashMap<>();
        Set<String> seenTextFingerprints = new HashSet<>();
        for (RetrievedItem item : scored) {
            String fingerprint = item.content() == null ? "" : item.content().replaceAll("\\s+", " ").trim();
            if (fingerprint.length() > 110) {
                fingerprint = fingerprint.substring(0, 110);
            }
            if (!seenTextFingerprints.add(fingerprint)) {
                continue;
            }
            String pageKey = item.sourceType() + ":" + item.documentId() + ":" + item.pageNumber();
            int countOnPage = docPageCounts.getOrDefault(pageKey, 0);
            if (countOnPage < 2) {
                docPageCounts.put(pageKey, countOnPage + 1);
                deduplicated.add(item);
                if (deduplicated.size() >= topK) break;
            }
        }
        queryCacheService.put(cacheKey, deduplicated);
        return deduplicated;
    }

    private double computeLexicalScore(
            List<String> queryTokens,
            String normalizedQuery,
            String searchableLower,
            Map<String, Integer> docFreq,
            int totalDocs
    ) {
        List<String> docTokens = tokenize(searchableLower);
        if (docTokens.isEmpty()) return 0.0;

        Set<String> docSet = new HashSet<>(docTokens);
        double matchedWeight = 0.0;
        double totalWeight = 0.0;
        int matchedCount = 0;

        for (String qt : queryTokens) {
            int df = docFreq.getOrDefault(qt, 1);
            double idf = Math.log(1.0 + (double) totalDocs / df);
            totalWeight += idf;

            if (docSet.contains(qt)) {
                matchedWeight += idf;
                matchedCount++;
            } else if (qt.length() >= 4) {
                String prefix = qt.substring(0, Math.min(qt.length(), 5));
                boolean partial = docSet.stream().anyMatch(dt -> dt.startsWith(prefix)
                        || (dt.length() >= 4 && qt.startsWith(dt.substring(0, 4))));
                if (partial) {
                    matchedWeight += idf * 0.65;
                    matchedCount++;
                }
            }
        }

        if (matchedCount == 0 || totalWeight == 0.0) return 0.0;
        if (queryTokens.size() >= 3 && matchedCount < 2) return 0.0;

        double coverage = matchedWeight / totalWeight;
        double phraseBonus = (normalizedQuery.length() >= 6 && searchableLower.contains(normalizedQuery)) ? 0.25 : 0.0;

        double bigramBonus = 0.0;
        if (queryTokens.size() >= 2) {
            int bigramHits = 0;
            for (int i = 0; i < queryTokens.size() - 1; i++) {
                String bigram = queryTokens.get(i) + " " + queryTokens.get(i + 1);
                if (searchableLower.contains(bigram)) bigramHits++;
            }
            bigramBonus = Math.min(0.20, bigramHits * 0.07);
        }

        return Math.min(0.99, coverage * 0.78 + phraseBonus + bigramBonus);
    }

    public List<String> tokenize(String text) {
        if (text == null || text.isBlank()) return List.of();
        String[] raw = SPLIT_PATTERN.split(text.toLowerCase(Locale.ROOT));
        List<String> tokens = new ArrayList<>();
        for (String t : raw) {
            if (t.length() < 2) continue;
            if (STOP_WORDS.contains(t)) continue;
            tokens.add(t);
        }
        return tokens;
    }

    private double roundScore(double val) {
        return Math.round(val * 1000.0) / 1000.0;
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
