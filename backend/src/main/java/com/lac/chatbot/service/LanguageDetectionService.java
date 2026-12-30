package com.lac.chatbot.service;

import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class LanguageDetectionService {

    public record DetectionResult(
            String languageCode,
            String detectionMethod,
            boolean codeMixed,
            double confidence
    ) {}

    private static final Set<String> TANGLISH_MARKERS = Set.of(
            "epdi", "eppadi", "enna", "enga", "evlo", "evvalavu", "pannanum", "pannalam",
            "sollunga", "sollu", "venum", "vendam", "irukku", "irukka", "illai", "illa",
            "kedaikum", "kidaikum", "kudunga", "theriyum", "theriyala", "nalla", "romba",
            "machan", "nanba", "vaanga", "ponga", "mudiyuma", "kaattunga", "pathi"
    );

    private static final Set<String> HINGLISH_MARKERS = Set.of(
            "kya", "kaise", "kab", "kahan", "kitna", "kitni", "hai", "hain", "tha",
            "chahiye", "chaahiye", "batao", "bataiye", "samjhao", "kare", "karen", "karna",
            "hoga", "milega", "milta", "nahi", "nahin", "kyun", "kyon", "meri",
            "aap", "bhai", "yaar", "zaroori", "jaankari", "jankari", "chhatravritti"
    );

    private static final Set<String> TENGLISH_MARKERS = Set.of(
            "ela", "enti", "ekkada", "eppudu", "entha", "cheppandi", "cheppu", "cheyali",
            "cheyyali", "kavali", "undhi", "undi", "ledu", "vastundi", "dorukutundi",
            "teliyadu", "gurinchi", "inka", "manchi", "chala", "meeru", "nenu"
    );

    private static final Set<String> MANGLISH_MARKERS = Set.of(
            "entha", "enthu", "engane", "evide", "eppol", "ethra", "parayu", "parayamo",
            "cheyyam", "cheyyanam", "venam", "undo", "illa", "kittumo", "ariyilla",
            "kurichu", "nalla", "valare", "ningal", "njan", "sherikkum"
    );

    private static final Pattern TOKEN_SPLIT = Pattern.compile("[\\s\\p{Punct}]+");

    public DetectionResult detect(String text, String manualOverride) {
        if (manualOverride != null && !manualOverride.isBlank() && !"auto".equalsIgnoreCase(manualOverride)) {
            String clean = manualOverride.trim().toLowerCase(Locale.ROOT);
            boolean mixed = containsMultipleScripts(text) || hasRomanizedMarkers(text);
            return new DetectionResult(clean, "manual_override", mixed, 1.0);
        }

        if (text == null || text.isBlank()) {
            return new DetectionResult("en", "default_empty", false, 0.5);
        }

        int tamil = 0, hindi = 0, telugu = 0, malayalam = 0, latin = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u0B80' && c <= '\u0BFF') tamil++;
            else if (c >= '\u0900' && c <= '\u097F') hindi++;
            else if (c >= '\u0C00' && c <= '\u0C7F') telugu++;
            else if (c >= '\u0D00' && c <= '\u0D7F') malayalam++;
            else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) latin++;
        }

        int indicTotal = tamil + hindi + telugu + malayalam;
        if (indicTotal > 0) {
            boolean codeMixed = hasSignificantLowercaseLatinWords(text);
            if (tamil >= hindi && tamil >= telugu && tamil >= malayalam) {
                return new DetectionResult("ta", "unicode_script", codeMixed, 0.96);
            }
            if (hindi >= tamil && hindi >= telugu && hindi >= malayalam) {
                return new DetectionResult("hi", "unicode_script", codeMixed, 0.96);
            }
            if (telugu >= tamil && telugu >= hindi && telugu >= malayalam) {
                return new DetectionResult("te", "unicode_script", codeMixed, 0.96);
            }
            return new DetectionResult("ml", "unicode_script", codeMixed, 0.96);
        }

        // Check romanized code-mixed markers (Tanglish, Hinglish, Tenglish, Manglish)
        String[] tokens = TOKEN_SPLIT.split(text.toLowerCase(Locale.ROOT));
        int taHits = 0, hiHits = 0, teHits = 0, mlHits = 0;
        for (String tok : tokens) {
            if (tok.isBlank()) continue;
            if (TANGLISH_MARKERS.contains(tok)) taHits++;
            if (HINGLISH_MARKERS.contains(tok)) hiHits++;
            if (TENGLISH_MARKERS.contains(tok)) teHits++;
            if (MANGLISH_MARKERS.contains(tok)) mlHits++;
        }

        int maxHits = Math.max(Math.max(taHits, hiHits), Math.max(teHits, mlHits));
        if (maxHits > 0) {
            if (taHits == maxHits) return new DetectionResult("ta", "romanized_code_mix", true, 0.82);
            if (hiHits == maxHits) return new DetectionResult("hi", "romanized_code_mix", true, 0.82);
            if (teHits == maxHits) return new DetectionResult("te", "romanized_code_mix", true, 0.82);
            return new DetectionResult("ml", "romanized_code_mix", true, 0.82);
        }

        return new DetectionResult("en", "latin_default", false, 0.90);
    }

    private boolean containsMultipleScripts(String text) {
        if (text == null) return false;
        boolean hasIndic = false;
        boolean hasLatin = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= '\u0900' && c <= '\u0DFF')) hasIndic = true;
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) hasLatin = true;
            if (hasIndic && hasLatin) return true;
        }
        return false;
    }

    private boolean hasSignificantLowercaseLatinWords(String text) {
        if (text == null) return false;
        int lowercaseWords = 0;
        for (String tok : TOKEN_SPLIT.split(text)) {
            if (tok.length() >= 3 && tok.chars().allMatch(ch -> ch >= 'a' && ch <= 'z')) {
                lowercaseWords++;
                if (lowercaseWords >= 2) return true;
            }
        }
        return false;
    }

    private boolean hasRomanizedMarkers(String text) {
        if (text == null) return false;
        for (String tok : TOKEN_SPLIT.split(text.toLowerCase(Locale.ROOT))) {
            if (TANGLISH_MARKERS.contains(tok) || HINGLISH_MARKERS.contains(tok)
                    || TENGLISH_MARKERS.contains(tok) || MANGLISH_MARKERS.contains(tok)) {
                return true;
            }
        }
        return false;
    }
}
