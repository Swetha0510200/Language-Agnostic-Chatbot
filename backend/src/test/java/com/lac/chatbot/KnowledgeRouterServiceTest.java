package com.lac.chatbot;

import com.lac.chatbot.service.GreetingService;
import com.lac.chatbot.service.KnowledgeRouterService;
import com.lac.chatbot.service.KnowledgeRouterService.KnowledgeRoute;
import com.lac.chatbot.service.MathEvaluationService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KnowledgeRouterServiceTest {

    private final KnowledgeRouterService router =
            new KnowledgeRouterService(new GreetingService(), new MathEvaluationService());

    @Test
    void routesGreetingsToGreeting() {
        assertThat(router.decideRoute("Hello!", "Hello!", List.of()))
                .isEqualTo(KnowledgeRoute.GREETING);
        assertThat(router.decideRoute("vanakkam", "vanakkam", List.of()))
                .isEqualTo(KnowledgeRoute.GREETING);
    }

    @Test
    void routesCodingMathLogicAndGeneralQuestionsWithoutScholarshipContext() {
        assertThat(router.decideRoute(
                "Explain binary search in Python",
                "Explain binary search in Python",
                List.of("Tell me about PM-USP scholarship")
        )).isEqualTo(KnowledgeRoute.CODING);

        assertThat(router.decideRoute(
                "Write a Java program to reverse a number",
                "Write a Java program to reverse a number",
                List.of()
        )).isEqualTo(KnowledgeRoute.CODING);

        assertThat(router.decideRoute(
                "How does photosynthesis work?",
                "How does photosynthesis work?",
                List.of()
        )).isEqualTo(KnowledgeRoute.GENERAL_AI);

        assertThat(router.decideRoute(
                "Solve the quadratic equation x^2 - 5x + 6 = 0",
                "Solve the quadratic equation x^2 - 5x + 6 = 0",
                List.of()
        )).isEqualTo(KnowledgeRoute.MATHEMATICS);

        assertThat(router.decideRoute(
                "₹800 with a 15% discount",
                "₹800 with a 15% discount",
                List.of()
        )).isEqualTo(KnowledgeRoute.MATHEMATICS);

        assertThat(router.decideRoute(
                "All roses are flowers. Some flowers fade quickly. Can we conclude all roses fade quickly?",
                "All roses are flowers. Some flowers fade quickly. Can we conclude all roses fade quickly?",
                List.of()
        )).isEqualTo(KnowledgeRoute.LOGICAL_REASONING);
    }

    @Test
    void routesScholarshipAndFollowUpQuestionsToDocumentRag() {
        assertThat(router.decideRoute(
                "Who is eligible for PM-USP Central Sector Scholarship?",
                "Who is eligible for PM-USP Central Sector Scholarship?",
                List.of()
        )).isEqualTo(KnowledgeRoute.DOCUMENT_RAG);

        assertThat(router.decideRoute(
                "உதவித்தொகை தகுதி என்ன?",
                "scholarship eligibility",
                List.of()
        )).isEqualTo(KnowledgeRoute.DOCUMENT_RAG);

        assertThat(router.decideRoute(
                "What is the income limit for it?",
                "What is the income limit for it?",
                List.of("Tell me about PM-USP scholarship")
        )).isEqualTo(KnowledgeRoute.DOCUMENT_RAG);
    }

    @Test
    void routesCurrentEventsToWebSearchAndCombinedQueriesToHybrid() {
        assertThat(router.decideRoute(
                "Latest ISRO mission updates in 2026",
                "Latest ISRO mission updates in 2026",
                List.of()
        )).isEqualTo(KnowledgeRoute.WEB_SEARCH);

        assertThat(router.decideRoute(
                "PM-USP scholarship eligibility and 2026 updated deadline",
                "PM-USP scholarship eligibility and 2026 updated deadline",
                List.of()
        )).isEqualTo(KnowledgeRoute.HYBRID_MULTI_SOURCE);
    }
}
