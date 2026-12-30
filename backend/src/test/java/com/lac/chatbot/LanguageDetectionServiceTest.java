package com.lac.chatbot;

import com.lac.chatbot.service.LanguageDetectionService;
import com.lac.chatbot.service.MixedLanguageService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LanguageDetectionServiceTest {

    private final LanguageDetectionService detectionService = new LanguageDetectionService();
    private final MixedLanguageService mixedLanguageService = new MixedLanguageService();

    @Test
    void detectsTamilUnicodeAndCodeMix() {
        var tamilOnly = detectionService.detect("விண்ணப்ப கட்டணம் எவ்வளவு?", null);
        assertThat(tamilOnly.languageCode()).isEqualTo("ta");
        assertThat(tamilOnly.codeMixed()).isFalse();

        var tanglish = detectionService.detect("scholarship epdi apply pannanum?", null);
        assertThat(tanglish.languageCode()).isEqualTo("ta");
        assertThat(tanglish.codeMixed()).isTrue();
    }

    @Test
    void detectsHindiTeluguMalayalamAndEnglish() {
        assertThat(detectionService.detect("आवेदन कैसे करें?", null).languageCode()).isEqualTo("hi");
        assertThat(detectionService.detect("దరఖాస్తు ఎలా చేయాలి?", null).languageCode()).isEqualTo("te");
        assertThat(detectionService.detect("അപേക്ഷ എങ്ങനെ സമർപ്പിക്കാം?", null).languageCode()).isEqualTo("ml");
        assertThat(detectionService.detect("What documents are needed?", null).languageCode()).isEqualTo("en");
        assertThat(detectionService.detect("Explain the scholarship rules.", null).languageCode()).isEqualTo("en");

        var tamilWithAcronym = detectionService.detect("PM-USP உதவித்தொகை என்ன?", null);
        assertThat(tamilWithAcronym.languageCode()).isEqualTo("ta");
        assertThat(tamilWithAcronym.codeMixed()).isFalse();
    }

    @Test
    void expandsMixedLanguageTokensForSearch() {
        String expanded = mixedLanguageService.expandForSearch("scholarship epdi apply pannanum");
        assertThat(expanded).contains("how", "procedure", "apply");
    }
}
