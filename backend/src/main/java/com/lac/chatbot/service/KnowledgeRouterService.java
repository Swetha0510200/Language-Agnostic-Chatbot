package com.lac.chatbot.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Intelligent lightweight Intent & Knowledge Router.
 * Classifies queries into specific routes so general AI, coding, mathematics, and logic questions
 * never trigger unrelated scholarship PDF retrieval.
 */
@Service
public class KnowledgeRouterService {

    public enum KnowledgeRoute {
        GREETING,
        MATHEMATICS,
        CODING,
        LOGICAL_REASONING,
        TRANSLATION,
        SUMMARIZATION,
        DOCUMENT_RAG,
        WEB_SEARCH,
        HYBRID_MULTI_SOURCE,
        GENERAL_AI
    }

    private static final Set<String> DOCUMENT_DOMAIN_KEYWORDS = Set.of(
            "scholarship", "fellowship", "stipend", "pm-usp", "pmusp", "pm-usha", "pmusha",
            "csss", "nsp", "national scholarship portal", "ugc", "aicte", "sjsgc",
            "pragati", "saksham", "swanath", "ishaan uday", "ishan uday", "single girl child",
            "vidyanjali", "uploaded document", "scheme guidelines", "nodal officer",
            "income ceiling", "bonafide", "aadhaar seeding", "pfms", "dbt", "renewal of scholarship",
            "உதவித்தொகை", "फेलोशिप", "छात्रवृत्ति", "ఉపకార", "സ്കോളർഷിപ്പ്"
    );

    private static final Set<String> CODING_KEYWORDS = Set.of(
            "write a program", "write program", "write code", "java program", "python program",
            "c program", "c++ program", "javascript", "typescript", "sql query", "mysql query",
            "binary search", "linked list", "two pointers", "sorting", "recursion", "scanner",
            "program to", "coding", "code for", "debug", "compiler error", "syntax error",
            "exception", "palindrome", "fibonacci", "prime number", "reverse a number",
            "reverse an array", "implement ", "function to", "algorithm"
    );

    private static final Set<String> MATH_KEYWORDS = Set.of(
            "calculate", "solve", "compute", "evaluate", "discount", "percentage", "percent",
            "arithmetic", "algebra", "equation", "calculus", "integral", "derivative",
            "matrix", "probability", "theorem", "pythagoras", "factorial", "average", "ratio",
            "simple interest", "compound interest", "aptitude", "profit", "loss"
    );

    private static final Set<String> LOGIC_KEYWORDS = Set.of(
            "all ", "some ", "conclude", "conclusion", "syllogism", "deduce", "logical",
            "true or false", "if and only if", "implies", "reasoning puzzle"
    );

    private static final Set<String> CURRENT_INFO_KEYWORDS = Set.of(
            "latest", "current", "currently", "today", "yesterday", "this week",
            "this month", "this year", "recent", "recently", "news", "breaking",
            "weather", "forecast", "stock price", "exchange rate", "live score",
            "who is the current", "prime minister of", "president of", "ceo of",
            "2025", "2026", "2027", "updated deadline", "new update", "current status"
    );

    private final GreetingService greetingService;
    private final MathEvaluationService mathEvaluationService;

    public KnowledgeRouterService(GreetingService greetingService, MathEvaluationService mathEvaluationService) {
        this.greetingService = greetingService;
        this.mathEvaluationService = mathEvaluationService;
    }

    public KnowledgeRoute decideRoute(String rawQuery, String expandedQuery, List<String> recentUserTurns) {
        if (greetingService.isGreetingOrPleasantry(rawQuery)) {
            return KnowledgeRoute.GREETING;
        }

        if (mathEvaluationService.tryEvaluate(rawQuery).isPresent()) {
            return KnowledgeRoute.MATHEMATICS;
        }

        String lower = rawQuery != null ? rawQuery.toLowerCase(Locale.ROOT).trim() : "";
        String combinedCurrent = (lower + " " + (expandedQuery != null ? expandedQuery : "")).toLowerCase(Locale.ROOT);
        String historyJoined = recentUserTurns != null ? String.join(" ", recentUserTurns).toLowerCase(Locale.ROOT) : "";

        boolean explicitDocIntent = containsAny(combinedCurrent, DOCUMENT_DOMAIN_KEYWORDS);
        boolean codingIntent = containsAny(combinedCurrent, CODING_KEYWORDS);
        boolean mathIntent = containsAny(combinedCurrent, MATH_KEYWORDS);
        boolean logicIntent = (lower.contains("conclude") || lower.contains("therefore") || lower.contains("can we conclude"))
                && containsAny(" " + lower + " ", LOGIC_KEYWORDS);
        boolean translateIntent = lower.startsWith("translate ") || lower.contains("translate this") || lower.contains("translate into");
        boolean summarizeIntent = (lower.startsWith("summarize") || lower.startsWith("summarise") || lower.contains("summary of"))
                && !explicitDocIntent;
        boolean currentInfoIntent = containsAny(combinedCurrent, CURRENT_INFO_KEYWORDS);

        boolean followUpDocContext = !codingIntent && !mathIntent && !logicIntent
                && recentUserTurns != null && !recentUserTurns.isEmpty()
                && containsAny(historyJoined, DOCUMENT_DOMAIN_KEYWORDS)
                && isLikelyFollowUp(rawQuery);

        boolean hasDocSignal = explicitDocIntent || followUpDocContext;

        if (codingIntent && !explicitDocIntent) {
            return KnowledgeRoute.CODING;
        }
        if (mathIntent && !explicitDocIntent) {
            return KnowledgeRoute.MATHEMATICS;
        }
        if (logicIntent && !explicitDocIntent) {
            return KnowledgeRoute.LOGICAL_REASONING;
        }
        if (translateIntent && !explicitDocIntent) {
            return KnowledgeRoute.TRANSLATION;
        }
        if (summarizeIntent) {
            return KnowledgeRoute.SUMMARIZATION;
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
