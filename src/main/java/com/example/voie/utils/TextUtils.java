package com.example.voie.utils;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vietnamese text utilities with 1-to-1 UTF-16 length-preserving accent stripping
 * and exact [start, end) tokenization aligned with VOIE pipeline specs.
 */
public final class TextUtils {

    private static final Map<Character, Character> VIET_MAP = new HashMap<>();
    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "[\\p{L}\\p{N}]+|[^\\s\\p{L}\\p{N}]",
            Pattern.UNICODE_CHARACTER_CLASS
    );

    static {
        String pairs = ""
                + "àaáaảaãaạaăaằaắaẳaẵaặaâaầaấaẩaẫaậa"
                + "đd"
                + "èeéeẻeẽeẹeêeềeếeểeễeệe"
                + "ìiíiỉiĩiịi"
                + "òoóoỏoõoọoôoồoốoổoỗoộoơoờoớoởoỡoợo"
                + "ùuúuủuũuụuưưừuứuửuữuựưu"
                + "ùyýyỷyỹyỵy";
        // Build clean explicit map
        VIET_MAP.clear();
        String[][] entries = {
                {"à","a"},{"á","a"},{"ả","a"},{"ã","a"},{"ạ","a"},
                {"ă","a"},{"ằ","a"},{"ắ","a"},{"ẳ","a"},{"ẵ","a"},{"ặ","a"},
                {"â","a"},{"ầ","a"},{"ấ","a"},{"ẩ","a"},{"ẫ","a"},{"ậ","a"},
                {"đ","d"},
                {"è","e"},{"é","e"},{"ẻ","e"},{"ẽ","e"},{"ẹ","e"},
                {"ê","e"},{"ề","e"},{"ế","e"},{"ể","e"},{"ễ","e"},{"ệ","e"},
                {"ì","i"},{"í","i"},{"ỉ","i"},{"ĩ","i"},{"ị","i"},
                {"ò","o"},{"ó","o"},{"ỏ","o"},{"õ","o"},{"ọ","o"},
                {"ô","o"},{"ồ","o"},{"ố","o"},{"ổ","o"},{"ỗ","o"},{"ộ","o"},
                {"ơ","o"},{"ờ","o"},{"ớ","o"},{"ở","o"},{"ỡ","o"},{"ợ","o"},
                {"ù","u"},{"ú","u"},{"ủ","u"},{"ũ","u"},{"ụ","u"},
                {"ư","u"},{"ừ","u"},{"ứ","u"},{"ử","u"},{"ữ","u"},{"ự","u"},
                {"ỳ","y"},{"ý","y"},{"ỷ","y"},{"ỹ","y"},{"ỵ","y"}
        };
        for (String[] pair : entries) {
            char lowerSrc = pair[0].charAt(0);
            char lowerDst = pair[1].charAt(0);
            VIET_MAP.put(lowerSrc, lowerDst);
            VIET_MAP.put(Character.toUpperCase(lowerSrc), Character.toUpperCase(lowerDst));
        }
        // Keep compiler happy if unused
        if (pairs.isEmpty()) {
            throw new IllegalStateException();
        }
    }

    private TextUtils() {
    }

    public static String toNfc(String text) {
        if (text == null) {
            return "";
        }
        return Normalizer.normalize(text, Normalizer.Form.NFC);
    }

    /**
     * Strips Vietnamese diacritics while strictly preserving 1-to-1 UTF-16 length on NFC input.
     */
    public static String stripAccents(String text) {
        String nfc = toNfc(text);
        StringBuilder out = new StringBuilder(nfc.length());
        for (int i = 0; i < nfc.length(); i++) {
            char ch = nfc.charAt(i);
            out.append(VIET_MAP.getOrDefault(ch, ch));
        }
        return out.toString();
    }

    public static String normalizeLookup(String text) {
        return stripAccents(text)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    public static boolean hasVietnameseAccents(String text) {
        String nfc = toNfc(text);
        for (int i = 0; i < nfc.length(); i++) {
            if (VIET_MAP.containsKey(nfc.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    public static List<Token> tokenizeWithOffsets(String text) {
        List<Token> tokens = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return tokens;
        }
        Matcher matcher = TOKEN_PATTERN.matcher(text);
        while (matcher.find()) {
            String tok = matcher.group();
            tokens.add(new Token(
                    tok,
                    matcher.start(),
                    matcher.end(),
                    tok.toLowerCase(Locale.ROOT),
                    stripAccents(tok).toLowerCase(Locale.ROOT)
            ));
        }
        return tokens;
    }

    public static boolean isWordBoundaryChar(String ch) {
        if (ch == null || ch.isEmpty()) {
            return true;
        }
        int cp = ch.codePointAt(0);
        return !Character.isLetterOrDigit(cp);
    }

    public static String normalizePhone(String rawPhone) {
        if (rawPhone == null) {
            return "";
        }
        String digits = rawPhone.replaceAll("[^0-9+]", "");
        if (digits.startsWith("+84")) {
            digits = "0" + digits.substring(3);
        } else if (digits.startsWith("84") && digits.length() >= 10) {
            digits = "0" + digits.substring(2);
        }
        return digits;
    }

    public static boolean isValidVnPhone(String rawPhone) {
        String normalized = normalizePhone(rawPhone);
        return normalized.matches("^0[1-9][0-9]{7,9}$");
    }

    public record Token(String text, int start, int end, String lower, String ascii) {
    }
}
