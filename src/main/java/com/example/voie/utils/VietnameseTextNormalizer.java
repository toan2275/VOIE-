package com.example.voie.utils;

import com.example.voie.entity.dto.response.OffsetMappingSegment;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline 4-step Vietnamese social-chat normalizer with exact [start, end)
 * Offset Alignment Map back to the original input text (BR-2.1).
 */
@Component
public class VietnameseTextNormalizer {

    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "(?:\\+?84|0)[0-9]+(?:[.\\-][0-9]+)+|(?:AT|SM|PL|HD|AK|SW|BL)-\\d{1,3}(?:-[A-Za-z0-9]+)*|[\\p{L}\\p{N}]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SKU_PATTERN = Pattern.compile(
            "^(?:AT|SM|PL|HD|AK|SW|BL)-?\\d{1,3}(?:-[A-Z0-9]+)*$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PHONE_SHAPE_PATTERN = Pattern.compile(
            "^(?:\\+?84|0)[0-9.\\-]{7,13}$"
    );
    private static final Pattern UNIT_EXCLUSION_PATTERN = Pattern.compile(
            "^\\d+(?:cm|mm|km|cl|ml|cc|kg|g|l|m\\d{1,2}|k|tr\\d*)$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern DISTRICT_WARD_PATTERN = Pattern.compile(
            "^(?:q|p|f)\\d{1,2}$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SZ_CONCAT_PATTERN = Pattern.compile(
            "^(sz|size)(xx?l|2xl|3xl|xl|xs|s|m|l|fs|freesize)$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PREFIX_QTY_CONCAT_PATTERN = Pattern.compile(
            "^(aophong|aothun|aosomi|aopolo|aohoodie|aosweater|aokhoac|aobalo|phong|thun|somi|polo|hoodie|sweater|khoac|ao|lay|dat|mua|ship|cho)(\\d{1,2}(?:cai|chiec|ao|bo|c)?[a-zà-ỹ]*)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern QTY_UNIT_CONCAT_PATTERN = Pattern.compile(
            "^(\\d{1,2}(?:cai|chiec|ao|bo|c))([a-zà-ỹ]{2,}|[sml])$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern COLOR_SIZE_UPPER_PATTERN = Pattern.compile(
            "^(den|trang|xanh|do|vang|hong|nau|xam|kem|be|ghi|navy|olive|re[uo])(S|M|L|XL|XXL|2XL|FS)$"
    );
    private static final Pattern QTY_SHORT_UNIT_PATTERN = Pattern.compile(
            "^(\\d{1,2})c$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> SPOKEN_DIGIT_SEPARATORS = Set.of(".", "-", ",", "/", ";");

    private static final Map<String, String> SPOKEN_DIGITS = Map.ofEntries(
            Map.entry("o", "0"),
            Map.entry("khong", "0"),
            Map.entry("linh", "0"),
            Map.entry("le", "0"),
            Map.entry("mot", "1"),
            Map.entry("mott", "1"),
            Map.entry("hai", "2"),
            Map.entry("ba", "3"),
            Map.entry("bon", "4"),
            Map.entry("tu", "4"),
            Map.entry("nam", "5"),
            Map.entry("lam", "5"),
            Map.entry("sau", "6"),
            Map.entry("bay", "7"),
            Map.entry("tam", "8"),
            Map.entry("chin", "9")
    );

    private static final Set<String> PHONE_CUE_TOKENS = Set.of(
            "sdt", "dt", "so", "zalo", "alo", "goi", "call", "hotline"
    );

    private static final Set<String> ADDRESS_PREV_TOKENS = Set.of(
            "so", "sn", "ngo", "hem", "ngach", "kiet", "to", "lo", "tang", "lau",
            "giao", "ship", "ve", "tai", "dia", "chi", "dc", "o"
    );

    private static final Set<String> ADDRESS_STREET_NEXT_TOKENS = Set.of(
            "nguyen", "tran", "le", "ly", "hoang", "phan", "pham", "vo", "hai", "ba",
            "cmt8", "cach", "duong", "pho", "ngo", "hem", "phuong", "quan"
    );

    private static final Set<String> VERB_FOLLOWING_DC = Set.of(
            "khong", "ko", "k", "kh", "chua", "roi", "r", "nhe", "nha", "a", "chu", "dau", "luon"
    );

    private static final Map<String, String> TEENCODE_DICT = Map.ofEntries(
            Map.entry("sz", "size"),
            Map.entry("sl", "số lượng"),
            Map.entry("sdt", "số điện thoại"),
            Map.entry("dt", "số điện thoại"),
            Map.entry("ko", "không"),
            Map.entry("k", "không"),
            Map.entry("kh", "không"),
            Map.entry("kg", "không"),
            Map.entry("ib", "inbox"),
            Map.entry("fs", "freeship"),
            Map.entry("bn", "bao nhiêu"),
            Map.entry("bao nhieu", "bao nhiêu"),
            Map.entry("hnay", "hôm nay"),
            Map.entry("trc", "trước"),
            Map.entry("aophong", "áo phông"),
            Map.entry("aothun", "áo thun"),
            Map.entry("aosomi", "áo sơ mi"),
            Map.entry("somi", "sơ mi"),
            Map.entry("aopolo", "áo polo"),
            Map.entry("aohoodie", "áo hoodie"),
            Map.entry("aosweater", "áo sweater"),
            Map.entry("aokhoac", "áo khoác"),
            Map.entry("aobalo", "áo ba lỗ"),
            Map.entry("hoddie", "hoodie"),
            Map.entry("tshirt", "áo thun"),
            Map.entry("t-shirt", "áo thun"),
            Map.entry("tee", "áo thun"),
            Map.entry("rep", "trả lời"),
            Map.entry("tks", "cảm ơn"),
            Map.entry("thanks", "cảm ơn"),
            Map.entry("okela", "ok"),
            Map.entry("okie", "ok"),
            Map.entry("ntn", "như thế nào"),
            Map.entry("đc", "địa chỉ"),
            Map.entry("dc", "địa chỉ"),
            Map.entry("dchi", "địa chỉ"),
            Map.entry("diachi", "địa chỉ"),
            Map.entry("sđt", "số điện thoại"),
            Map.entry("sdth", "số điện thoại"),
            Map.entry("mk", "mình"),
            Map.entry("mh", "mình"),
            Map.entry("tui", "tôi"),
            Map.entry("bnh", "bao nhiêu"),
            Map.entry("bnhieu", "bao nhiêu"),
            Map.entry("nhiu", "nhiêu"),
            Map.entry("trl", "trả lời"),
            Map.entry("lh", "liên hệ"),
            Map.entry("ck", "chuyển khoản"),
            Map.entry("hn", "Hà Nội"),
            Map.entry("hcm", "TP.HCM"),
            Map.entry("tphcm", "TP.HCM"),
            Map.entry("sg", "Sài Gòn")
    );

    public record Result(
            String rawText,
            String nfcOriginalText,
            String normalizedText,
            boolean changed,
            List<OffsetMappingSegment> offsetMap
    ) {
    }

    public record OriginalSpan(
            int start,
            int end,
            String text
    ) {
    }

    public Result normalize(String rawText) {
        String safeRaw = rawText == null ? "" : rawText;

        TrackedText tracked = buildInitialNfcTrackedText(safeRaw);
        String nfcOriginal = tracked.text();

        tracked = applyConcatSplitting(tracked);
        tracked = applySpokenPhoneConversion(tracked);
        tracked = applyTeencodeDictionary(tracked);

        String normalizedText = tracked.text();
        boolean changed = !normalizedText.equals(safeRaw);
        List<OffsetMappingSegment> segments = tracked.toOffsetSegments(safeRaw);

        return new Result(safeRaw, nfcOriginal, normalizedText, changed, segments);
    }

    /**
     * Projects a [normStart, normEnd) span on {@code normalizedText} back onto {@code originalText}.
     */
    public OriginalSpan projectToOriginal(
            String originalText,
            List<OffsetMappingSegment> offsetMap,
            int normStart,
            int normEnd) {
        if (originalText == null || offsetMap == null || offsetMap.isEmpty()) {
            return new OriginalSpan(0, 0, "");
        }
        int clampedStart = Math.max(0, normStart);
        int clampedEnd = Math.max(clampedStart, normEnd);

        int minOrig = Integer.MAX_VALUE;
        int maxOrig = -1;

        for (OffsetMappingSegment seg : offsetMap) {
            if (seg.getNormEnd() <= clampedStart || seg.getNormStart() >= clampedEnd) {
                continue;
            }
            if (seg.getOrigStart() == seg.getOrigEnd()) {
                continue;
            }
            int segOrigStart = seg.getOrigStart();
            int segOrigEnd = seg.getOrigEnd();
            if ("IDENTITY".equals(seg.getRule())
                    && seg.getNormEnd() - seg.getNormStart() == segOrigEnd - segOrigStart) {
                int localStart = Math.max(clampedStart - seg.getNormStart(), 0);
                int localEnd = Math.min(clampedEnd - seg.getNormStart(), seg.getNormEnd() - seg.getNormStart());
                minOrig = Math.min(minOrig, segOrigStart + localStart);
                maxOrig = Math.max(maxOrig, segOrigStart + localEnd);
            } else {
                minOrig = Math.min(minOrig, segOrigStart);
                maxOrig = Math.max(maxOrig, segOrigEnd);
            }
        }

        if (minOrig == Integer.MAX_VALUE || maxOrig < minOrig) {
            return new OriginalSpan(0, 0, "");
        }
        int safeStart = Math.min(minOrig, originalText.length());
        int safeEnd = Math.min(maxOrig, originalText.length());
        return new OriginalSpan(safeStart, safeEnd, originalText.substring(safeStart, safeEnd));
    }

    private TrackedText buildInitialNfcTrackedText(String rawText) {
        if (rawText.isEmpty()) {
            return new TrackedText(List.of());
        }
        String nfc = TextUtils.toNfc(rawText);
        if (nfc.equals(rawText)) {
            return new TrackedText(List.of(new Chunk(0, rawText.length(), rawText, "IDENTITY")));
        }

        List<Chunk> chunks = new ArrayList<>();
        int i = 0;
        while (i < rawText.length()) {
            int start = i;
            i += Character.charCount(rawText.codePointAt(i));
            while (i < rawText.length() && isCombiningMark(rawText.codePointAt(i))) {
                i += Character.charCount(rawText.codePointAt(i));
            }
            String piece = rawText.substring(start, i);
            String pieceNfc = Normalizer.normalize(piece, Normalizer.Form.NFC);
            chunks.add(new Chunk(start, i, pieceNfc, pieceNfc.equals(piece) ? "IDENTITY" : "UNICODE_NFC"));
        }
        return new TrackedText(mergeAdjacentIdentity(chunks));
    }

    private boolean isCombiningMark(int codePoint) {
        int type = Character.getType(codePoint);
        return type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK;
    }

    private TrackedText applyConcatSplitting(TrackedText tracked) {
        String text = tracked.text();
        List<TokenSpan> tokens = scanWordTokens(text);
        if (tokens.isEmpty()) {
            return tracked;
        }

        List<Integer> insertPositions = new ArrayList<>();
        for (int idx = 0; idx < tokens.size(); idx++) {
            TokenSpan token = tokens.get(idx);
            String rawTok = token.text();
            if (shouldSkipConcatSplit(rawTok)) {
                continue;
            }
            if (QTY_SHORT_UNIT_PATTERN.matcher(rawTok).matches() && isAddressHouseNumberContext(tokens, idx)) {
                continue;
            }
            List<Integer> splits = new ArrayList<>();
            splitSegment(rawTok, token.start(), splits);
            insertPositions.addAll(splits);
        }

        if (insertPositions.isEmpty()) {
            return tracked;
        }

        insertPositions.sort(Comparator.naturalOrder());
        List<Edit> edits = new ArrayList<>();
        int prev = -1;
        for (int pos : insertPositions) {
            if (pos != prev && pos > 0 && pos < text.length()) {
                edits.add(new Edit(pos, pos, " ", "CONCAT_SPLIT"));
                prev = pos;
            }
        }
        return tracked.applyEdits(edits);
    }

    private void splitSegment(String segment, int baseOffset, List<Integer> outOffsets) {
        if (segment.length() < 3 || shouldSkipConcatSplit(segment)) {
            return;
        }

        Matcher szMatcher = SZ_CONCAT_PATTERN.matcher(segment);
        if (szMatcher.matches()) {
            outOffsets.add(baseOffset + szMatcher.group(1).length());
            return;
        }

        Matcher prefixMatcher = PREFIX_QTY_CONCAT_PATTERN.matcher(segment);
        if (prefixMatcher.matches()) {
            int split = prefixMatcher.group(1).length();
            outOffsets.add(baseOffset + split);
            splitSegment(prefixMatcher.group(2), baseOffset + split, outOffsets);
            return;
        }

        Matcher qtyMatcher = QTY_UNIT_CONCAT_PATTERN.matcher(segment);
        if (qtyMatcher.matches()) {
            int split = qtyMatcher.group(1).length();
            outOffsets.add(baseOffset + split);
            splitSegment(qtyMatcher.group(2), baseOffset + split, outOffsets);
            return;
        }

        Matcher colorSizeMatcher = COLOR_SIZE_UPPER_PATTERN.matcher(segment);
        if (colorSizeMatcher.matches()) {
            outOffsets.add(baseOffset + colorSizeMatcher.group(1).length());
        }
    }

    private boolean shouldSkipConcatSplit(String token) {
        return SKU_PATTERN.matcher(token).matches()
                || PHONE_SHAPE_PATTERN.matcher(token).matches()
                || UNIT_EXCLUSION_PATTERN.matcher(token).matches()
                || DISTRICT_WARD_PATTERN.matcher(token).matches();
    }

    private boolean isAddressHouseNumberContext(List<TokenSpan> tokens, int idx) {
        String prevAscii = idx > 0 ? TextUtils.normalizeLookup(tokens.get(idx - 1).text()) : "";
        String nextRaw = idx + 1 < tokens.size() ? tokens.get(idx + 1).text() : "";
        String nextAscii = TextUtils.normalizeLookup(nextRaw);
        if (ADDRESS_PREV_TOKENS.contains(prevAscii)) {
            return true;
        }
        return ADDRESS_STREET_NEXT_TOKENS.contains(nextAscii)
                || (!nextRaw.isEmpty() && Character.isUpperCase(nextRaw.charAt(0)));
    }

    private TrackedText applySpokenPhoneConversion(TrackedText tracked) {
        String text = tracked.text();
        List<TokenSpan> tokens = scanWordTokens(text);
        if (tokens.isEmpty()) {
            return tracked;
        }

        List<Edit> edits = new ArrayList<>();
        int i = 0;
        while (i < tokens.size()) {
            String ascii = TextUtils.stripAccents(tokens.get(i).text()).toLowerCase(Locale.ROOT);
            if (!SPOKEN_DIGITS.containsKey(ascii)) {
                i++;
                continue;
            }

            int startIdx = i;
            int endIdx = i;
            StringBuilder digits = new StringBuilder(SPOKEN_DIGITS.get(ascii));

            while (endIdx + 1 < tokens.size()) {
                TokenSpan cur = tokens.get(endIdx);
                TokenSpan next = tokens.get(endIdx + 1);
                String gap = text.substring(cur.end(), next.start());
                if (!isAllowedSpokenPhoneGap(gap)) {
                    break;
                }
                String nextAscii = TextUtils.stripAccents(next.text()).toLowerCase(Locale.ROOT);
                String digit = SPOKEN_DIGITS.get(nextAscii);
                if (digit == null) {
                    break;
                }
                digits.append(digit);
                endIdx++;
            }

            boolean hasCueBefore = startIdx > 0 && PHONE_CUE_TOKENS.contains(
                    TextUtils.stripAccents(tokens.get(startIdx - 1).text()).toLowerCase(Locale.ROOT)
            );
            String phoneDigits = digits.toString();
            boolean validPhoneRun = (phoneDigits.length() >= 9 && phoneDigits.length() <= 11
                    && (phoneDigits.startsWith("0") || phoneDigits.startsWith("84")))
                    || (hasCueBefore && phoneDigits.length() >= 8 && phoneDigits.length() <= 12);

            if (validPhoneRun) {
                edits.add(new Edit(
                        tokens.get(startIdx).start(),
                        tokens.get(endIdx).end(),
                        phoneDigits,
                        "PHONE_WORDS"
                ));
                i = endIdx + 1;
            } else {
                i++;
            }
        }

        return edits.isEmpty() ? tracked : tracked.applyEdits(edits);
    }

    private boolean isAllowedSpokenPhoneGap(String gap) {
        String trimmed = gap.trim();
        if (trimmed.isEmpty()) {
            return true;
        }
        return SPOKEN_DIGIT_SEPARATORS.contains(trimmed);
    }

    private TrackedText applyTeencodeDictionary(TrackedText tracked) {
        String text = tracked.text();
        List<TokenSpan> tokens = scanWordTokens(text);
        if (tokens.isEmpty()) {
            return tracked;
        }

        List<Edit> edits = new ArrayList<>();
        for (int idx = 0; idx < tokens.size(); idx++) {
            TokenSpan token = tokens.get(idx);
            String raw = token.text();
            if (SKU_PATTERN.matcher(raw).matches() || PHONE_SHAPE_PATTERN.matcher(raw).matches()) {
                continue;
            }

            String lower = TextUtils.toNfc(raw).toLowerCase(Locale.ROOT);
            String ascii = TextUtils.stripAccents(lower);
            String prevAscii = idx > 0 ? TextUtils.normalizeLookup(tokens.get(idx - 1).text()) : "";
            String nextAscii = idx + 1 < tokens.size() ? TextUtils.normalizeLookup(tokens.get(idx + 1).text()) : "";

            // Short quantity like "2c" -> "2 cái" unless address house number ("12c Nguyễn Trãi")
            Matcher shortQty = QTY_SHORT_UNIT_PATTERN.matcher(raw);
            if (shortQty.matches()) {
                if (!isAddressHouseNumberContext(tokens, idx)) {
                    edits.add(new Edit(token.start(), token.end(), shortQty.group(1) + " cái", "QTY_SHORT"));
                }
                continue;
            }

            // Disambiguate "dc" / "đc": verb "được" vs address cue "địa chỉ"
            if ("đc".equals(lower) || "dc".equals(ascii)) {
                boolean isVerbContext = VERB_FOLLOWING_DC.contains(nextAscii)
                        || Set.of("co", "la", "giao", "ship", "lay", "doi").contains(prevAscii);
                edits.add(new Edit(token.start(), token.end(), isVerbContext ? "được" : "địa chỉ", "TEENCODE"));
                continue;
            }

            // Guard "k" / "kg" after weight number ("55 kg")
            if ("kg".equals(ascii) && idx > 0 && tokens.get(idx - 1).text().matches("\\d+")) {
                continue;
            }

            // Guard standalone "s"/"m"/"l" vs size vs ambiguous short words
            String replacement = TEENCODE_DICT.get(lower);
            if (replacement == null) {
                replacement = TEENCODE_DICT.get(ascii);
            }
            if (replacement != null && !replacement.equals(raw)) {
                // Guard "hn" if inside a phone or SKU; already skipped above.
                edits.add(new Edit(token.start(), token.end(), replacement, "TEENCODE"));
            }
        }

        return edits.isEmpty() ? tracked : tracked.applyEdits(edits);
    }

    private List<TokenSpan> scanWordTokens(String text) {
        List<TokenSpan> list = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(text);
        while (matcher.find()) {
            list.add(new TokenSpan(matcher.start(), matcher.end(), matcher.group()));
        }
        return list;
    }

    private List<Chunk> mergeAdjacentIdentity(List<Chunk> chunks) {
        if (chunks.isEmpty()) {
            return chunks;
        }
        List<Chunk> merged = new ArrayList<>();
        Chunk current = chunks.get(0);
        for (int i = 1; i < chunks.size(); i++) {
            Chunk next = chunks.get(i);
            if ("IDENTITY".equals(current.rule())
                    && "IDENTITY".equals(next.rule())
                    && current.origEnd() == next.origStart()) {
                current = new Chunk(
                        current.origStart(),
                        next.origEnd(),
                        current.normText() + next.normText(),
                        "IDENTITY"
                );
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);
        return merged;
    }

    private record TokenSpan(int start, int end, String text) {
    }

    private record Edit(int start, int end, String replacement, String rule) {
    }

    private record Chunk(int origStart, int origEnd, String normText, String rule) {
        int normLength() {
            return normText.length();
        }
    }

    private static final class TrackedText {
        private final List<Chunk> chunks;
        private final String fullText;

        private TrackedText(List<Chunk> chunks) {
            this.chunks = chunks;
            StringBuilder sb = new StringBuilder();
            for (Chunk c : chunks) {
                sb.append(c.normText());
            }
            this.fullText = sb.toString();
        }

        String text() {
            return fullText;
        }

        TrackedText applyEdits(List<Edit> rawEdits) {
            if (rawEdits == null || rawEdits.isEmpty()) {
                return this;
            }
            List<Edit> sorted = new ArrayList<>(rawEdits);
            sorted.sort(Comparator.comparingInt(Edit::start).thenComparingInt(Edit::end));

            List<Chunk> result = new ArrayList<>();
            int cursorNorm = 0;
            for (Edit edit : sorted) {
                if (edit.start() < cursorNorm || edit.end() < edit.start() || edit.end() > fullText.length()) {
                    continue;
                }
                if (edit.start() > cursorNorm) {
                    appendSlice(cursorNorm, edit.start(), null, result);
                }
                if (edit.start() == edit.end()) {
                    result.add(new Chunk(
                            resolveOrigBoundary(edit.start()),
                            resolveOrigBoundary(edit.start()),
                            edit.replacement(),
                            edit.rule()
                    ));
                } else {
                    int[] origRange = resolveOrigRange(edit.start(), edit.end());
                    result.add(new Chunk(origRange[0], origRange[1], edit.replacement(), edit.rule()));
                }
                cursorNorm = edit.end();
            }
            if (cursorNorm < fullText.length()) {
                appendSlice(cursorNorm, fullText.length(), null, result);
            }
            return new TrackedText(result);
        }

        private void appendSlice(int sliceStart, int sliceEnd, String overrideRule, List<Chunk> out) {
            int pos = 0;
            for (Chunk c : chunks) {
                int cStart = pos;
                int cEnd = pos + c.normLength();
                pos = cEnd;
                if (cEnd <= sliceStart || cStart >= sliceEnd) {
                    continue;
                }
                int localStart = Math.max(0, sliceStart - cStart);
                int localEnd = Math.min(c.normLength(), sliceEnd - cStart);
                if (localEnd <= localStart) {
                    continue;
                }
                String subNorm = c.normText().substring(localStart, localEnd);
                if ("IDENTITY".equals(c.rule()) && (c.origEnd() - c.origStart()) == c.normLength()) {
                    out.add(new Chunk(
                            c.origStart() + localStart,
                            c.origStart() + localEnd,
                            subNorm,
                            overrideRule != null ? overrideRule : c.rule()
                    ));
                } else {
                    out.add(new Chunk(
                            c.origStart(),
                            c.origEnd(),
                            subNorm,
                            overrideRule != null ? overrideRule : c.rule()
                    ));
                }
            }
        }

        private int resolveOrigBoundary(int normPos) {
            int pos = 0;
            for (Chunk c : chunks) {
                int cStart = pos;
                int cEnd = pos + c.normLength();
                pos = cEnd;
                if (normPos <= cStart) {
                    return c.origStart();
                }
                if (normPos < cEnd) {
                    if ("IDENTITY".equals(c.rule()) && (c.origEnd() - c.origStart()) == c.normLength()) {
                        return c.origStart() + (normPos - cStart);
                    }
                    return c.origStart();
                }
                if (normPos == cEnd) {
                    return c.origEnd();
                }
            }
            return chunks.isEmpty() ? 0 : chunks.get(chunks.size() - 1).origEnd();
        }

        private int[] resolveOrigRange(int normStart, int normEnd) {
            int minOrig = Integer.MAX_VALUE;
            int maxOrig = -1;
            int pos = 0;
            for (Chunk c : chunks) {
                int cStart = pos;
                int cEnd = pos + c.normLength();
                pos = cEnd;
                if (cEnd <= normStart || cStart >= normEnd) {
                    continue;
                }
                if ("IDENTITY".equals(c.rule()) && (c.origEnd() - c.origStart()) == c.normLength()) {
                    int localStart = Math.max(0, normStart - cStart);
                    int localEnd = Math.min(c.normLength(), normEnd - cStart);
                    minOrig = Math.min(minOrig, c.origStart() + localStart);
                    maxOrig = Math.max(maxOrig, c.origStart() + localEnd);
                } else {
                    minOrig = Math.min(minOrig, c.origStart());
                    maxOrig = Math.max(maxOrig, c.origEnd());
                }
            }
            if (minOrig == Integer.MAX_VALUE || maxOrig < minOrig) {
                int b = resolveOrigBoundary(normStart);
                return new int[]{b, b};
            }
            return new int[]{minOrig, maxOrig};
        }

        List<OffsetMappingSegment> toOffsetSegments(String rawText) {
            List<OffsetMappingSegment> segments = new ArrayList<>();
            int normCursor = 0;
            for (Chunk c : chunks) {
                int normStart = normCursor;
                int normEnd = normCursor + c.normLength();
                normCursor = normEnd;
                int s = Math.max(0, Math.min(c.origStart(), rawText.length()));
                int e = Math.max(s, Math.min(c.origEnd(), rawText.length()));
                segments.add(OffsetMappingSegment.builder()
                        .normStart(normStart)
                        .normEnd(normEnd)
                        .origStart(s)
                        .origEnd(e)
                        .origText(rawText.substring(s, e))
                        .normText(c.normText())
                        .rule(c.rule())
                        .build());
            }
            return segments;
        }
    }
}
