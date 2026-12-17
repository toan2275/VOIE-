package com.example.voie.utils;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Anti-hallucination verification guards for LLM normalization and order confirmation outputs (BR-2.2).
 */
public final class LlmOutputGuard {

    private static final Pattern PHONE_CLUSTER_PATTERN = Pattern.compile(
            "(?<!\\d)(?:(?:\\+?84|0)(?:[.\\-\\s]?\\d){7,10}|\\d{9,11})(?!\\d)"
    );

    private LlmOutputGuard() {
    }

    public static Set<String> extractNormalizedPhoneClusters(String text) {
        Set<String> result = new LinkedHashSet<>();
        if (text == null || text.isBlank()) {
            return result;
        }
        Matcher matcher = PHONE_CLUSTER_PATTERN.matcher(text);
        while (matcher.find()) {
            String digits = matcher.group().replaceAll("[^0-9]", "");
            if (digits.startsWith("84") && (digits.length() == 10 || digits.length() == 11)) {
                digits = "0" + digits.substring(2);
            }
            if (digits.length() >= 8 && digits.length() <= 12) {
                result.add(digits);
            }
        }
        return result;
    }

    /**
     * Verifies LLM output did not invent, alter, or drop phone digit clusters compared with source text.
     */
    public static boolean passesPhoneGuard(
            String rawOriginal,
            String offlineNormalized,
            String llmCandidate) {
        if (llmCandidate == null || llmCandidate.isBlank()) {
            return false;
        }
        Set<String> rawPhones = extractNormalizedPhoneClusters(rawOriginal);
        Set<String> offlinePhones = extractNormalizedPhoneClusters(offlineNormalized);
        Set<String> llmPhones = extractNormalizedPhoneClusters(llmCandidate);

        Set<String> allowedPhones = new LinkedHashSet<>(rawPhones);
        if (rawPhones.isEmpty() && !offlinePhones.isEmpty()) {
            allowedPhones.addAll(offlinePhones);
        }

        if (allowedPhones.isEmpty()) {
            return llmPhones.isEmpty();
        }
        if (!llmPhones.equals(allowedPhones)) {
            return false;
        }
        return rawPhones.isEmpty() || llmPhones.containsAll(rawPhones);
    }

    /**
     * Verifies polished confirmation message keeps customer phones and exact order total.
     */
    public static boolean passesOrderConfirmationGuard(
            String rawInputPhone,
            Integer expectedTotalVnd,
            String llmMessage) {
        if (llmMessage == null || llmMessage.isBlank()) {
            return false;
        }
        if (rawInputPhone != null && !rawInputPhone.isBlank()) {
            Set<String> expectedPhones = extractNormalizedPhoneClusters(rawInputPhone);
            Set<String> messagePhones = extractNormalizedPhoneClusters(llmMessage);
            if (!expectedPhones.isEmpty() && !messagePhones.containsAll(expectedPhones)) {
                return false;
            }
        }
        if (expectedTotalVnd != null && expectedTotalVnd > 0) {
            String messageDigits = llmMessage.replaceAll("[.,\\s]", "");
            if (!messageDigits.contains(String.valueOf(expectedTotalVnd))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Verifies conversational CSKH replies do not invent phone numbers absent from the conversation context.
     */
    public static boolean passesReplyPhoneGuard(String allowedSourceText, String llmReply) {
        if (llmReply == null || llmReply.isBlank()) {
            return false;
        }
        Set<String> replyPhones = extractNormalizedPhoneClusters(llmReply);
        if (replyPhones.isEmpty()) {
            return true;
        }
        Set<String> allowedPhones = extractNormalizedPhoneClusters(allowedSourceText);
        return allowedPhones.containsAll(replyPhones);
    }
}
