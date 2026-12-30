package com.lac.chatbot.service;

import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles conversational greetings, introductions, and pleasantries naturally in the
 * user's preferred language without requiring PDF document retrieval.
 */
@Service
public class GreetingService {

    private static final Pattern INTRO_NAME_PATTERN = Pattern.compile(
            "(?i)^(?:hi+|hello|hey)\\s*[,!.]*\\s*(?:i\\s+am|i'm|im|this\\s+is|my\\s+name\\s+is)\\s+([A-Za-z][A-Za-z\\s]{0,28})$");

    private static final Set<String> GREETING_PHRASES = Set.of(
            "hi", "hello", "hey", "hii", "hiii", "hiiii", "good morning", "good afternoon",
            "good evening", "how are you", "how r u", "whats up", "what's up",
            "greetings", "vanakkam", "வணக்கம்", "namaste", "namaskar", "नमस्ते",
            "नमस्कार", "నమస్కారం", "നമസ്കാരം", "thanks", "thank you", "thank u",
            "nandri", "நன்றி", "dhanyawad", "धन्यवाद", "bye", "goodbye"
    );

    private static final Map<String, String> GREETING_RESPONSES = Map.of(
            "en", "Hi! Nice to meet you. How can I help you today?",
            "ta", "வணக்கம்! இன்று நான் உங்களுக்கு எவ்வாறு உதவ முடியும்?",
            "hi", "नमस्ते! आज मैं आपकी कैसे मदद कर सकता हूँ?",
            "te", "నమస్కారం! ఈరోజు నేను మీకు ఎలా సహాయపడగలను?",
            "ml", "നമസ്കാരം! ഇന്ന് ഞാൻ നിങ്ങളെ എങ്ങനെ സഹായിക്കാം?"
    );

    private static final Map<String, String> THANKS_RESPONSES = Map.of(
            "en", "You're welcome! Let me know if you have any more questions.",
            "ta", "நன்றி! மேலும் ஏதேனும் கேள்விகள் இருந்தால் கேளுங்கள்.",
            "hi", "आपका स्वागत है! अगर कोई और प्रश्न हो तो बेझिझक पूछें।",
            "te", "ధన్యవాదాలు! మీకు ఇంకేమైనా ప్రశ్నలు ఉంటే అడగండి.",
            "ml", "സ്വാഗതം! കൂടുതൽ ചോദ്യങ്ങളുണ്ടെങ്കിൽ ചോദിക്കൂ."
    );

    public boolean isGreetingOrPleasantry(String rawText) {
        if (rawText == null || rawText.isBlank()) return false;
        String trimmed = rawText.trim().replaceAll("[!.,?]+$", "").replaceAll("\\s+", " ");
        if (INTRO_NAME_PATTERN.matcher(trimmed).matches()) {
            return true;
        }
        String cleaned = trimmed.toLowerCase(Locale.ROOT);
        if (cleaned.length() > 45) return false;
        if (GREETING_PHRASES.contains(cleaned)) return true;
        return cleaned.matches("^(?:hi+|hello|hey)\\b.*") && cleaned.length() < 22
                || cleaned.startsWith("good morning")
                || cleaned.startsWith("good afternoon")
                || cleaned.startsWith("good evening")
                || cleaned.startsWith("how are you");
    }

    public String buildReply(String rawText, String targetLang) {
        String trimmed = rawText != null ? rawText.trim().replaceAll("[!.,?]+$", "").replaceAll("\\s+", " ") : "";
        String lang = targetLang != null ? targetLang.toLowerCase(Locale.ROOT) : "en";

        Matcher introMatcher = INTRO_NAME_PATTERN.matcher(trimmed);
        if (introMatcher.matches()) {
            String rawName = introMatcher.group(1).trim();
            String safeName = rawName.length() > 25 ? rawName.substring(0, 25).trim() : rawName;
            return switch (lang) {
                case "ta" -> "வணக்கம் " + safeName + "! உங்களைச் சந்தித்ததில் மகிழ்ச்சி. இன்று நான் உங்களுக்கு எவ்வாறு உதவ முடியும்?";
                case "hi" -> "नमस्ते " + safeName + "! आपसे मिलकर अच्छा लगा। आज मैं आपकी कैसे मदद कर सकता हूँ?";
                case "te" -> "నమస్కారం " + safeName + "! మిమ్మల్ని కలవడం చాలా ఆనందంగా ఉంది. ఈరోజు నేను మీకు ఎలా సహాయపడగలను?";
                case "ml" -> "നമസ്കാരം " + safeName + "! നിങ്ങളെ പരിചയപ്പെട്ടതിൽ സന്തോഷം. ഇന്ന് ഞാൻ നിങ്ങളെ എങ്ങനെ സഹായിക്കാം?";
                default -> "Hi " + safeName + "! Nice to meet you. How can I help you today?";
            };
        }

        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.contains("thank") || lower.contains("nandri") || lower.contains("நன்றி")
                || lower.contains("धन्यवाद") || lower.contains("dhanyawad") || lower.contains("bye")) {
            return THANKS_RESPONSES.getOrDefault(lang, THANKS_RESPONSES.get("en"));
        }
        if (lower.contains("how are you") || lower.contains("how r u")) {
            return switch (lang) {
                case "ta" -> "நான் நன்றாக இருக்கிறேன், நன்றி! இன்று நான் உங்களுக்கு எவ்வாறு உதவ முடியும்?";
                case "hi" -> "मैं बिल्कुल ठीक हूँ, धन्यवाद! आज मैं आपकी क्या मदद कर सकता हूँ?";
                default -> "I'm doing great, thanks for asking! How can I help you today?";
            };
        }
        return GREETING_RESPONSES.getOrDefault(lang, GREETING_RESPONSES.get("en"));
    }
}
