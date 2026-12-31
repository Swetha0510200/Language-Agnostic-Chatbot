package com.lac.chatbot.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Intelligent Knowledge Router that selects the appropriate pipeline for a query:
 * - GREETING: Conversational greetings and pleasantries
 * - DOCUMENT_RAG: Scholarship, fellowship, education scheme, or PDF-specific queries
 * - WEB_SEARCH: Current/real-time external queries (news, latest events, prices, weather)
 * - HYBRID_MULTI_SOURCE: Queries needing both verified PDF guidelines and current/external info
 * - GENERAL_AI: General knowledge, coding, math, writing, conceptual questions (never attaches irrelevant scholarship PDFs)
 */
@Service
public class KnowledgeRouterService {

    public enum KnowledgeRoute {
        GREETING,
        DOCUMENT_RAG,
        WEB_SEARCH,
        HYBRID_MULTI_SOURCE,
        GENERAL_AI
    }

    private static final Set<String> DOCUMENT_DOMAIN_KEYWORDS = Set.of(
            "scholarship", "fellowship", "stipend", "pm-usp", "pmusp", "pm-usha", "pmusha",
            "csss", "nsp", "national scholarship portal", "ugc", "aicte", "sjsgc",
            "pragati", "saksham", "swanath", "ishaan uday", "ishan uday", "single girl child",
            "vidyanjali", "pdf", "uploaded document", "scheme guidelines", "nodal officer",
            "income ceiling", "tuition fee", "bonafide", "marksheet", "caste certificate",
            "domicile", "aadhaar seeding", "pfms", "dbt", "renewal of scholarship",
            "உதவித்தொகை", "फेलोशिप", "छात्रवृत्ति", "ఉపకార", "സ്കോളർഷിപ്പ്"
    );

    private static final Set<String> GENERAL_CODING_MATH_KEYWORDS = Set.of(
            "java", "python", "javascript", "typescript", "react", "spring boot", "sql",
            "mysql", "html", "css", "algorithm", "data structure", "binary search",
            "linked list", "sorting", "recursion", "oop", "polymorphism", "inheritance",
            "code", "coding", "program", "function", "debug", "compile", "syntax",
            "math", "mathematics", "equation", "algebra", "calculus", "integral",
            "derivative", "matrix", "probability", "theorem", "pythagoras", "factorial",
            "write a poem", "write an essay", "essay on", "draft an email", "story about",
            "photosynthesis", "gravity", "quantum", "solar system", "newton", "relativity",
            "artificial intelligence", "machine learning", "neural network", "explain what is"
    );

    private static final Set<String> CURRENT_INFO_KEYWORDS = Set.of(
            "latest", "current", "currently", "today", "yesterday", "this week",
            "this month", "this year", "recent", "recently", "news", "breaking",
            "weather", "forecast", "stock price", "exchange rate", "live score",
            "who is the current", "prime minister of", "president of", "ceo of",
            "2025", "2026", "2027", "updated deadline", "new update", "current status"
    );

    private final GreetingService greetingService;

    public KnowledgeRouterService(GreetingService greetingService) {
        this.greetingService = greetingService;
    }

    public KnowledgeRoute decideRoute(String rawQuery, String expandedQuery, List<String> recentUserTurns) {
        if (greetingService.isGreetingOrPleasantry(rawQuery)) {
            return KnowledgeRoute.GREETING;
        }

        String combinedCurrent = ((rawQuery != null ? rawQuery : "") + " " + (expandedQuery != null ? expandedQuery : ""))
                .toLowerCase(Locale.ROOT);
        String historyJoined = recentUserTurns != null ? String.join(" ", recentUserTurns).toLowerCase(Locale.ROOT) : "";

        boolean explicitDocIntent = containsAny(combinedCurrent, DOCUMENT_DOMAIN_KEYWORDS);
        boolean codingOrGeneralIntent = containsAny(combinedCurrent, GENERAL_CODING_MATH_KEYWORDS);
        boolean currentInfoIntent = containsAny(combinedCurrent, CURRENT_INFO_KEYWORDS);

        // If the current question is an ambiguous follow-up (e.g. "what is the income limit?")
        // and the recent conversation was about scholarships/documents, inherit document intent.
        boolean followUpDocContext = !codingOrGeneralIntent
                && recentUserTurns != null && !recentUserTurns.isEmpty()
                && containsAny(historyJoined, DOCUMENT_DOMAIN_KEYWORDS)
                && isLikelyFollowUp(rawQuery);

        boolean hasDocSignal = explicitDocIntent || followUpDocContext;

        if (codingOrGeneralIntent && !explicitDocIntent) {
            return currentInfoIntent ? KnowledgeRoute.WEB_SEARCH : KnowledgeRoute.GENERAL_AI;
        }

        if (hasDocSignal && currentInfoIntent) {
            return KnowledgeRoute.HYBRID_MULTI_SOURCE;
        }

        if (hasDocSignal) {
            return KnowledgeRoute.DOCUMENT_RAG;
        }

        if (currentInfoIntent) {
            return KnowledgeRoute.WEB_SEARCH;
        }

        return KnowledgeRoute.GENERAL_AI;
    }

    private boolean isLikelyFollowUp(String q) {
        if (q == null) return false;
        String lower = " " + q.toLowerCase(Locale.ROOT).replaceAll("[?!.,]+", " ") + " ";
        return lower.matches(".*\\b(it|its|this|that|they|them|their|those|there|such|income|deadline|renewal|eligibility|amount|documents)\\b.*")
                || lower.contains("what about") || lower.contains("how about") || lower.contains("tell me more");
    }

    private boolean containsAny(String haystack, Set<String> needles) {
        for (String n : needles) {
            if (haystack.contains(n)) {
                return true;
            }
        }
        return false;
    }
}
