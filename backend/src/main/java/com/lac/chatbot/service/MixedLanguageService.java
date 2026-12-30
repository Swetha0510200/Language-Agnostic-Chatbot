package com.lac.chatbot.service;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Expands code-mixed queries (Tanglish, Hinglish, Tenglish, Manglish),
 * regional Indic terminology (Tamil, Hindi, Telugu, Malayalam), and shorthand
 * into cross-lingual Education & Scholarship search terms while preserving the original question.
 */
@Service
public class MixedLanguageService {

    private static final Pattern SPLIT_PATTERN = Pattern.compile("[\\s,?!.;:\"'()\\[\\]]+");

    private static final Map<String, String> CROSS_LINGUAL_GLOSSARY = Map.ofEntries(
            // Tamil & Tanglish
            Map.entry("epdi", "how procedure process apply"),
            Map.entry("eppadi", "how procedure process apply"),
            Map.entry("enna", "what details"),
            Map.entry("enga", "where portal website"),
            Map.entry("evlo", "how much amount rupees fee"),
            Map.entry("evvalavu", "how much amount rupees fee"),
            Map.entry("pannanum", "apply submit process"),
            Map.entry("pannalam", "apply eligible"),
            Map.entry("sollunga", "explain details"),
            Map.entry("venum", "required documents needed"),
            Map.entry("kedaikum", "eligible scholarship get"),
            Map.entry("kidaikum", "eligible scholarship get"),
            Map.entry("pathi", "about guidelines"),
            Map.entry("உதவித்தொகை", "scholarship fellowship scheme grant"),
            Map.entry("கல்வி", "education college university school"),
            Map.entry("மாணவர்", "student students"),
            Map.entry("மாணவர்கள்", "students"),
            Map.entry("தகுதி", "eligibility criteria eligible qualify"),
            Map.entry("விண்ணப்பம்", "application apply"),
            Map.entry("விண்ணப்பிக்க", "apply application"),
            Map.entry("கட்டணம்", "fee tuition fees amount"),
            Map.entry("தொகை", "amount rupees financial assistance"),
            Map.entry("ஆவணங்கள்", "documents certificates required"),
            Map.entry("சான்றிதழ்", "certificate income caste"),
            Map.entry("வருமான", "income family annual"),
            Map.entry("வருமானம்", "income annual ceiling"),
            Map.entry("மதிப்பெண்", "marks percentage percentile"),
            Map.entry("வங்கி", "bank account dbt pfms"),
            Map.entry("புதுப்பிக்க", "renewal continue"),
            Map.entry("எப்படி", "how procedure steps apply"),
            Map.entry("என்ன", "what details"),
            Map.entry("யார்", "who eligible"),
            Map.entry("கடைசி", "last deadline date"),
            // Hindi & Hinglish
            Map.entry("kya", "what"),
            Map.entry("kaise", "how procedure steps apply"),
            Map.entry("kab", "when date deadline"),
            Map.entry("kahan", "where portal"),
            Map.entry("kitna", "how much amount fee rupees"),
            Map.entry("kaun", "who eligible"),
            Map.entry("chahiye", "required documents needed"),
            Map.entry("batao", "explain details"),
            Map.entry("bataiye", "explain details"),
            Map.entry("jaankari", "information guidelines"),
            Map.entry("jankari", "information guidelines"),
            Map.entry("छात्रवृत्ति", "scholarship fellowship scheme grant"),
            Map.entry("फेलोशिप", "fellowship"),
            Map.entry("शिक्षा", "education college university"),
            Map.entry("छात्र", "student students"),
            Map.entry("पात्रता", "eligibility criteria eligible"),
            Map.entry("योग्यता", "qualification eligibility merit"),
            Map.entry("आवेदन", "application apply online"),
            Map.entry("शुल्क", "fee tuition fees"),
            Map.entry("राशि", "amount rupees financial assistance"),
            Map.entry("दस्तावेज़", "documents required certificates"),
            Map.entry("दस्तावेज", "documents required certificates"),
            Map.entry("प्रमाणपत्र", "certificate income caste"),
            Map.entry("आय", "income annual family"),
            Map.entry("अंक", "marks percentage"),
            Map.entry("बैंक", "bank account dbt"),
            Map.entry("नवीनीकरण", "renewal"),
            Map.entry("कैसे", "how procedure steps apply"),
            Map.entry("कौन", "who eligible"),
            Map.entry("अंतिम", "last deadline date"),
            // Telugu & Tenglish
            Map.entry("ela", "how procedure steps"),
            Map.entry("enti", "what details"),
            Map.entry("eppudu", "when date deadline"),
            Map.entry("entha", "how much amount fee"),
            Map.entry("evaru", "who eligible"),
            Map.entry("cheppandi", "explain details"),
            Map.entry("cheyali", "apply process"),
            Map.entry("kavali", "required needed"),
            Map.entry("ఉపకార", "scholarship grant"),
            Map.entry("అర్హత", "eligibility criteria eligible"),
            Map.entry("దరఖాస్తు", "application apply"),
            Map.entry("ఫీజు", "fee tuition amount"),
            Map.entry("పత్రాలు", "documents certificates required"),
            Map.entry("విద్య", "education college university"),
            // Malayalam & Manglish
            Map.entry("engane", "how procedure steps"),
            Map.entry("enthu", "what details"),
            Map.entry("eppol", "when date deadline"),
            Map.entry("ethra", "how much amount fee"),
            Map.entry("parayu", "explain details"),
            Map.entry("cheyyanam", "apply process"),
            Map.entry("venam", "required needed"),
            Map.entry("സ്കോളർഷിപ്പ്", "scholarship grant"),
            Map.entry("യോഗ്യത", "eligibility criteria"),
            Map.entry("അപേക്ഷ", "application apply"),
            Map.entry("ഫീസ്", "fee tuition amount"),
            Map.entry("രേഖകൾ", "documents required"),
            Map.entry("വിദ്യാഭ്യാസം", "education"),
            // Shorthand / abbreviations
            Map.entry("docs", "documents certificates"),
            Map.entry("doc", "document"),
            Map.entry("info", "information guidelines"),
            Map.entry("elig", "eligibility"),
            Map.entry("nsp", "national scholarship portal"),
            Map.entry("ugc", "university grants commission fellowship"),
            Map.entry("csss", "central sector scheme scholarship pm-usp")
    );

    public String expandForSearch(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return "";
        }
        List<String> expanded = new ArrayList<>();
        expanded.add(rawQuery.trim());

        String[] tokens = SPLIT_PATTERN.split(rawQuery.toLowerCase(Locale.ROOT));
        Set<String> added = new LinkedHashSet<>();
        for (String token : tokens) {
            if (token.isBlank()) continue;
            String mapped = CROSS_LINGUAL_GLOSSARY.get(token);
            if (mapped != null) {
                added.add(mapped);
            }
        }
        if (!added.isEmpty()) {
            expanded.addAll(added);
        }
        return String.join(" ", expanded);
    }
}
