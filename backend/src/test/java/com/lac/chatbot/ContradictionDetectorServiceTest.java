package com.lac.chatbot;

import com.lac.chatbot.service.ContradictionDetectorService;
import com.lac.chatbot.service.RetrievalService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ContradictionDetectorServiceTest {

    private final ContradictionDetectorService detector = new ContradictionDetectorService();

    @Test
    void detectsConflictingPercentagesAcrossDocuments() {
        var doc1 = new RetrievalService.RetrievedItem(
                "DOCUMENT", 1L, "Scholarship Policy", "policy1.pdf", 1, "Tuition",
                "Academic Affairs", null, "en",
                "The merit scholarship covers 75% of annual tuition fees.", null, 0.8, true);
        var doc2 = new RetrievalService.RetrievedItem(
                "DOCUMENT", 2L, "Revised Circular", "policy2.pdf", 1, "Tuition",
                "Finance Office", null, "en",
                "Under the revised circular, the merit scholarship covers 50% of tuition fees.", null, 0.75, true);

        String warning = detector.detectContradictions(List.of(doc1, doc2));
        assertThat(warning).isNotNull().contains("75%").contains("50%");
    }
}
