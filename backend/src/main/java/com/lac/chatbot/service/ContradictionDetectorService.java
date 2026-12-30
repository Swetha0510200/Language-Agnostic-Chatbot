package com.lac.chatbot.service;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks retrieved chunks across distinct documents for potentially conflicting
 * numeric claims (percentages, amounts, dates/years, deadlines) or opposing
 * policy statements ("mandatory"/"required" vs "not required"/"exempt").
 */
@Service
public class ContradictionDetectorService {

    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+(?:[.,]\\d+)?%?");

    public String detectContradictions(List<RetrievalService.RetrievedItem> items) {
        if (items == null || items.size() < 2) {
            return null;
        }

        // Compare top items from distinct documents
        Map<String, RetrievalService.RetrievedItem> bySource = new LinkedHashMap<>();
        for (RetrievalService.RetrievedItem item : items) {
            String key = item.sourceType() + ":" + item.documentId();
            bySource.putIfAbsent(key, item);
        }
        if (bySource.size() < 2) {
            return null;
        }

        List<RetrievalService.RetrievedItem> distinct = new ArrayList<>(bySource.values());
        RetrievalService.RetrievedItem first = distinct.get(0);
        RetrievalService.RetrievedItem second = distinct.get(1);

        String c1 = first.content().toLowerCase(Locale.ROOT);
        String c2 = second.content().toLowerCase(Locale.ROOT);

        boolean firstPositiveReq = c1.contains("mandatory") || c1.contains("required") || c1.contains("eligible");
        boolean secondNegativeReq = c2.contains("not required") || c2.contains("not mandatory") || c2.contains("not eligible") || c2.contains("exempt");
        boolean secondPositiveReq = c2.contains("mandatory") || c2.contains("required") || c2.contains("eligible");
        boolean firstNegativeReq = c1.contains("not required") || c1.contains("not mandatory") || c1.contains("not eligible") || c1.contains("exempt");

        if ((firstPositiveReq && secondNegativeReq) || (secondPositiveReq && firstNegativeReq)) {
            return String.format(
                    "Potential policy conflict detected between '%s' (p.%d) and '%s' (p.%d). Please verify both source excerpts carefully.",
                    first.title(), first.pageNumber(), second.title(), second.pageNumber()
            );
        }

        Set<String> nums1 = extractSignificantNumbers(c1);
        Set<String> nums2 = extractSignificantNumbers(c2);
        if (!nums1.isEmpty() && !nums2.isEmpty() && !nums1.equals(nums2)) {
            Set<String> diff = new LinkedHashSet<>(nums1);
            diff.removeAll(nums2);
            Set<String> diff2 = new LinkedHashSet<>(nums2);
            diff2.removeAll(nums1);
            if (!diff.isEmpty() && !diff2.isEmpty()) {
                return String.format(
                        "Different numeric values/dates appear across sources ('%s' p.%d cites %s while '%s' p.%d cites %s). Review both cited sources.",
                        first.title(), first.pageNumber(), String.join(", ", diff),
                        second.title(), second.pageNumber(), String.join(", ", diff2)
                );
            }
        }

        return null;
    }

    private Set<String> extractSignificantNumbers(String text) {
        Set<String> set = new LinkedHashSet<>();
        Matcher m = NUMBER_PATTERN.matcher(text);
        while (m.find()) {
            String token = m.group();
            // Ignore tiny section numbers 1, 2, 3 unless percentage
            if (token.endsWith("%") || token.length() >= 3) {
                set.add(token);
            }
            if (set.size() >= 4) break;
        }
        return set;
    }
}
