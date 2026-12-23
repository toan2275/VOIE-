package com.example.voie.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure utility for parsing Vietnamese customer body measurements (height/weight),
 * estimating clothing size tiers, extracting post material/shipping facts, and
 * formatting LLM helper text.
 */
public final class CustomerMeasurementHelper {

    private static final int MIN_WEIGHT_KG = 25;
    private static final int MAX_WEIGHT_KG = 180;
    private static final int MIN_HEIGHT_CM = 135;
    private static final int MAX_HEIGHT_CM = 210;
    private static final int MAX_EXTRACTED_POST_FACTS = 2;

    private static final Pattern WEIGHT_VALUE_PATTERN = Pattern.compile(
            "(?<!\\d)(\\d{2,3})\\s*(?:kg|can|ky)(?![a-z])"
    );
    private static final Pattern HEIGHT_METER_PATTERN = Pattern.compile(
            "(?:1\\s*m\\s*(\\d{1,2})|\\bm\\s*([4-9]\\d))(?![\\da-z])"
    );
    private static final Pattern HEIGHT_CM_PATTERN = Pattern.compile(
            "(?<!\\d)(1[4-9]\\d)\\s*cm(?![a-z])"
    );
    private static final Pattern POST_SENTENCE_SPLIT_PATTERN = Pattern.compile("[\\n.;•]+");
    private static final Pattern POST_MATERIAL_FACT_PATTERN = Pattern.compile(
            "\\b(chat lieu|chat vai|vai|cotton|pique|ni|du|gio|lop|form|co dan|co gian|tham hut|mac mat|day dan|thiet ke|kieu dang|co tron|co be)\\b"
    );
    private static final Pattern POST_SHIPPING_FACT_PATTERN = Pattern.compile(
            "\\b(ship|freeship|free ship|phi ship|giao hang|van chuyen|doi tra|kiem tra|cod|nhanh|toan quoc)\\b"
    );

    private CustomerMeasurementHelper() {
    }

    public static Integer parseWeightKg(String normalizedLookup) {
        if (normalizedLookup == null || normalizedLookup.isBlank()) {
            return null;
        }
        Matcher matcher = WEIGHT_VALUE_PATTERN.matcher(normalizedLookup);
        if (!matcher.find()) {
            return null;
        }
        try {
            int kg = Integer.parseInt(matcher.group(1));
            return (kg >= MIN_WEIGHT_KG && kg <= MAX_WEIGHT_KG) ? kg : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static Integer parseHeightCm(String normalizedLookup) {
        if (normalizedLookup == null || normalizedLookup.isBlank()) {
            return null;
        }
        Matcher cmMatcher = HEIGHT_CM_PATTERN.matcher(normalizedLookup);
        if (cmMatcher.find()) {
            try {
                int cm = Integer.parseInt(cmMatcher.group(1));
                return (cm >= MIN_HEIGHT_CM && cm <= MAX_HEIGHT_CM) ? cm : null;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        Matcher meterMatcher = HEIGHT_METER_PATTERN.matcher(normalizedLookup);
        if (meterMatcher.find()) {
            String decimalPart = (meterMatcher.group(1) != null && !meterMatcher.group(1).isBlank())
                    ? meterMatcher.group(1)
                    : meterMatcher.group(2);
            if (decimalPart != null && !decimalPart.isBlank()) {
                try {
                    int val = Integer.parseInt(decimalPart);
                    int cm = decimalPart.length() == 1 ? 100 + val * 10 : 100 + val;
                    return (cm >= MIN_HEIGHT_CM && cm <= MAX_HEIGHT_CM) ? cm : null;
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    public static int estimateSizeTier(Integer weightKg, Integer heightCm) {
        int tier;
        if (weightKg != null) {
            if (weightKg <= 52) tier = 0;       // S
            else if (weightKg <= 62) tier = 1;  // M
            else if (weightKg <= 72) tier = 2;  // L
            else if (weightKg <= 82) tier = 3;  // XL
            else tier = 4;                      // XXL
        } else {
            if (heightCm < 162) tier = 0;
            else if (heightCm <= 168) tier = 1;
            else if (heightCm <= 175) tier = 2;
            else if (heightCm <= 182) tier = 3;
            else tier = 4;
        }
        if (heightCm != null) {
            if (heightCm >= 176 && tier < 2) {
                tier = 2;
            } else if (heightCm >= 182 && tier < 3) {
                tier = 3;
            }
        }
        return tier;
    }

    public static String buildMeasurementDesc(Integer weightKg, Integer heightCm) {
        List<String> parts = new ArrayList<>();
        if (heightCm != null) {
            parts.add("cao " + (heightCm / 100) + "m" + String.format("%02d", heightCm % 100));
        }
        if (weightKg != null) {
            parts.add("nặng " + weightKg + "kg");
        }
        return String.join(", ", parts);
    }

    public static String extractRelevantPostFacts(String postContent, boolean forMaterial, boolean forShipping) {
        if (postContent == null || postContent.isBlank()) {
            return "";
        }
        String[] segments = POST_SENTENCE_SPLIT_PATTERN.split(postContent);
        List<String> matched = new ArrayList<>();
        for (String seg : segments) {
            String trimmed = seg == null ? "" : seg.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String norm = TextUtils.normalizeLookup(trimmed);
            boolean hitMaterial = forMaterial && POST_MATERIAL_FACT_PATTERN.matcher(norm).find();
            boolean hitShipping = forShipping && POST_SHIPPING_FACT_PATTERN.matcher(norm).find();
            if (hitMaterial || hitShipping) {
                matched.add(trimmed);
                if (matched.size() >= MAX_EXTRACTED_POST_FACTS) {
                    break;
                }
            }
        }
        return String.join("; ", matched);
    }

    public static String formatVnd(Integer amount) {
        if (amount == null) {
            return "0đ";
        }
        NumberFormat nf = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
        return nf.format(amount) + "đ";
    }

    public static String cleanLlmPlainText(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length() >= 2) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
        }
        return TextUtils.toNfc(trimmed);
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
