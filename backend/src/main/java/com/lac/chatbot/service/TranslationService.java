package com.lac.chatbot.service;

import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class TranslationService {

    public record TranslationOutcome(
            String text,
            boolean externalApiUsed,
            boolean translated,
            String notice
    ) {}

    private static final Map<String, String> UNVERIFIED_MESSAGES = Map.of(
            "en", "Information could not be found in the verified documents or configured external services. To avoid fabricating details, I cannot provide an unverified answer.",
            "ta", "சரிபார்க்கப்பட்ட ஆவணங்கள் அல்லது இணைக்கப்பட்ட வெளிப்புற சேவைகளில் இதற்கான தகவல் கிடைக்கவில்லை. தவறான தகவலைத் தவிர்க்க, உறுதிப்படுத்தப்படாத பதிலை வழங்க முடியாது.",
            "hi", "सत्यापित दस्तावेज़ों या कॉन्फ़िगर की गई बाहरी सेवाओं में यह जानकारी नहीं मिली। गलत जानकारी से बचने के लिए मैं असत्यापित उत्तर नहीं दे सकता।",
            "te", "ధృవీకరించబడిన పత్రాలు లేదా కాన్ఫిగర్ చేసిన బాహ్య సేవలలో ఈ సమాచారం కనుగొనబడలేదు. తప్పుడు సమాచారాన్ని నివారించడానికి, ధృవీకరించని సమాధానం ఇవ్వలేను.",
            "ml", "സാധൂകരിച്ച രേഖകളിലോ ബാഹ്യ സേവനങ്ങളിലോ ഈ വിവരം കണ്ടെത്താനായില്ല. തെറ്റായ വിവരങ്ങൾ ഒഴിവാക്കാൻ സാധൂകരിക്കാത്ത ഉത്തരം നൽകാനാവില്ല."
    );

    private static final Map<String, String> VERIFIED_HEADER = Map.of(
            "en", "Answer from Verified Knowledge Base",
            "ta", "சரிபார்க்கப்பட்ட ஆவணங்களிலிருந்து பதில்",
            "hi", "सत्यापित दस्तावेज़ों से प्राप्त उत्तर",
            "te", "ధృవీకరించబడిన పత్రాల నుండి సమాధానం",
            "ml", "സാധൂകരിച്ച രേഖകളിൽ നിന്നുള്ള ഉത്തരം"
    );

    private static final Map<String, String> TRANSLATION_UNAVAILABLE_PREFIX = Map.of(
            "ta", "குறிப்பு: முழு தமிழ் மொழிபெயர்ப்பிற்கு BHASHINI அல்லது LLM API விசைகள் அமைக்கப்படவில்லை. எனவே சரிபார்க்கப்பட்ட மூல ஆவண விவரங்கள் கீழே துல்லியமாக வழங்கப்படுகின்றன:",
            "hi", "सूचना: पूर्ण हिंदी अनुवाद के लिए BHASHINI या LLM API कुंजी कॉन्फ़िगर नहीं है। इसलिए सत्यापित स्रोत जानकारी नीचे सटीक रूप से दिखाई गई है:",
            "te", "గమనిక: పూర్తి తెలుగు అనువాదం కోసం BHASHINI లేదా LLM API కీలు కాన్ఫిగర్ చేయబడలేదు. ధృవీకరించబడిన మూల సమాచారం క్రింద ఇవ్వబడింది:",
            "ml", "കുറിപ്പ്: പൂർണ്ണമായ മലയാളം വിവർത്തനത്തിനായി BHASHINI അല്ലെങ്കിൽ LLM API കീകൾ സജ്ജീകരിച്ചിട്ടില്ല. സാധൂകരിച്ച ഉറവിട വിവരം ചുവടെ നൽകുന്നു:"
    );

    private final BhashiniService bhashiniService;

    public TranslationService(BhashiniService bhashiniService) {
        this.bhashiniService = bhashiniService;
    }

    public TranslationOutcome translate(String text, String sourceLang, String targetLang) {
        if (text == null || text.isBlank()) {
            return new TranslationOutcome("", false, false, null);
        }
        if (sourceLang != null && sourceLang.equalsIgnoreCase(targetLang)) {
            return new TranslationOutcome(text, false, false, null);
        }

        BhashiniService.BhashiniResult bhashiniResult = bhashiniService.translate(
                text,
                sourceLang != null ? sourceLang : "en",
                targetLang != null ? targetLang : "en"
        );
        if (bhashiniResult.success() && bhashiniResult.output() != null) {
            return new TranslationOutcome(bhashiniResult.output(), true, true, "Translated via BHASHINI NMT");
        }

        String notice = bhashiniResult.configured()
                ? "BHASHINI translation temporarily unavailable (" + bhashiniResult.errorMessage() + "). Showing verified source content."
                : "Translation provider (BHASHINI / multilingual LLM) is not configured; showing verified source content without broken or simulated translation.";

        return new TranslationOutcome(text, false, false, notice);
    }

    public String getUnverifiedNotice(String langCode) {
        if (langCode == null) return UNVERIFIED_MESSAGES.get("en");
        return UNVERIFIED_MESSAGES.getOrDefault(langCode.toLowerCase(), UNVERIFIED_MESSAGES.get("en"));
    }

    public String getVerifiedHeader(String langCode) {
        if (langCode == null) return VERIFIED_HEADER.get("en");
        return VERIFIED_HEADER.getOrDefault(langCode.toLowerCase(), VERIFIED_HEADER.get("en"));
    }

    public String getLocalizedTranslationUnavailablePrefix(String langCode) {
        if (langCode == null) return "";
        return TRANSLATION_UNAVAILABLE_PREFIX.getOrDefault(langCode.toLowerCase(),
                "Notice: Translation service is not configured; showing verified source content accurately below:");
    }
}
