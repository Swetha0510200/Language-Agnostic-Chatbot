package com.lac.chatbot;

import com.lac.chatbot.config.AppProperties;
import com.lac.chatbot.service.LlmAnswerService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LlmAnswerServiceTest {

    @Test
    void ollamaConfigurationDoesNotRequireApiKey() {
        AppProperties.Llm llm = new AppProperties.Llm();
        llm.setProvider("ollama");
        llm.setBaseUrl("http://localhost:11434");
        llm.setModel("qwen3:4b");
        llm.setApiKey("");
        assertThat(llm.isConfigured()).isTrue();

        llm.setProvider("gemini");
        assertThat(llm.isConfigured()).isFalse();

        llm.setApiKey("test-key");
        assertThat(llm.isConfigured()).isTrue();

        llm.setProvider("none");
        assertThat(llm.isConfigured()).isFalse();
    }

    @Test
    void stripsPairedAndOrphanThinkingTagsWithoutDamagingFinalAnswer() {
        String paired = "<think>\nLet me reason step by step.\n1 + 1 = 2.\n</think>\n\nBinary search runs in **O(log n)** time.";
        assertThat(LlmAnswerService.stripThinkingContent(paired))
                .isEqualTo("Binary search runs in **O(log n)** time.");

        String orphanClosing = "We need to explain Python.\nLet's draft clearly.\n</think>\n\nPython is a high-level programming language.";
        assertThat(LlmAnswerService.stripThinkingContent(orphanClosing))
                .isEqualTo("Python is a high-level programming language.");

        String cleanCode = "```python\ndef search(nums, target):\n    return 0\n```";
        assertThat(LlmAnswerService.stripThinkingContent(cleanCode))
                .isEqualTo(cleanCode);

        String leakedMonologue = "Okay, the user is asking what AI is. Let me structure this clearly.\n\nArtificial Intelligence (AI) enables computers to learn and reason.";
        assertThat(LlmAnswerService.stripThinkingContent(leakedMonologue))
                .isEqualTo("Artificial Intelligence (AI) enables computers to learn and reason.");
    }
}
