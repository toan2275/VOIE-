package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.BenchmarkEvaluateRequest;
import com.example.voie.entity.dto.request.ExtractRequest;
import com.example.voie.entity.dto.response.BenchmarkFieldComparisonResponse;
import com.example.voie.entity.dto.response.BenchmarkLiveEvalResponse;
import com.example.voie.entity.dto.response.BenchmarkLiveSampleResultResponse;
import com.example.voie.entity.dto.response.ExtractResponse;
import com.example.voie.entity.dto.response.FieldResultResponse;
import com.example.voie.entity.enums.EntityLabel;
import com.example.voie.entity.enums.ExtractionMethod;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.service.ExtractionService;
import com.example.voie.service.ReferenceDataService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ReferenceDataServiceImpl implements ReferenceDataService {

    private static final List<String> ALL_FIELD_NAMES = List.of(
            EntityLabel.ITEM.name(),
            EntityLabel.ATTR_COLOR.name(),
            EntityLabel.ATTR_SIZE.name(),
            EntityLabel.QTY.name(),
            EntityLabel.NAME.name(),
            EntityLabel.PHONE.name(),
            EntityLabel.ADDR.name(),
            EntityLabel.TIME.name(),
            EntityLabel.PRICE_NOTE.name()
    );

    private static final Map<String, String> PHENOMENON_LABELS = Map.of(
            "accented", "Có dấu chuẩn",
            "unaccented", "Không dấu",
            "abbreviation", "Viết tắt / Teencode",
            "missing_fields", "Thiếu thông tin",
            "ambiguous", "Mơ hồ",
            "out_of_catalog", "Ngoài danh mục",
            "typo", "Lỗi gõ nhẹ",
            "price_note", "Ghi chú giá"
    );

    private final ObjectMapper objectMapper;
    private final ExtractionService extractionService;

    private Map<String, Object> benchmarksCache = Map.of();
    private Map<String, Object> conversationsCache = Map.of();
    private List<Map<String, Object>> evalSamplesCache = List.of();

    @PostConstruct
    void initReferenceData() {
        this.benchmarksCache = Collections.unmodifiableMap(readJsonMap("reference/benchmarks.json"));
        this.conversationsCache = Collections.unmodifiableMap(readJsonMap("reference/conversations.json"));
        this.evalSamplesCache = Collections.unmodifiableList(readJsonList("reference/eval_samples.json"));
    }

    @Override
    public Map<String, Object> getQuickSamples() {
        List<Map<String, String>> quickList = new ArrayList<>();
        Map<String, Integer> perPhenomenonCount = new LinkedHashMap<>();

        for (Map<String, Object> sample : evalSamplesCache) {
            String phenomenon = stringValue(sample.get("primary_phenomenon"));
            int count = perPhenomenonCount.getOrDefault(phenomenon, 0);
            if (count >= 2) {
                continue;
            }
            perPhenomenonCount.put(phenomenon, count + 1);
            String labelPrefix = PHENOMENON_LABELS.getOrDefault(phenomenon, phenomenon);
            String sampleId = stringValue(sample.get("id"));
            String text = stringValue(sample.get("text"));

            Map<String, String> item = new LinkedHashMap<>();
            item.put("label", labelPrefix + " #" + (count + 1) + " (" + sampleId + ")");
            item.put("text", text);
            quickList.add(item);
        }

        return Map.of("samples", quickList);
    }

    @Override
    public Map<String, Object> getConversations() {
        return conversationsCache;
    }

    @Override
    public Map<String, Object> getBenchmarks() {
        return benchmarksCache;
    }

    @Override
    public BenchmarkLiveEvalResponse evaluateLiveM3(BenchmarkEvaluateRequest request) {
        BenchmarkEvaluateRequest safeReq = request != null ? request : new BenchmarkEvaluateRequest();
        boolean useLlm = Boolean.TRUE.equals(safeReq.getUseLlm());
        String customText = safeReq.getCustomText() != null ? safeReq.getCustomText().trim() : "";
        String phenomenonFilter = normalizePhenomenonFilter(safeReq.getPhenomenon());

        if (!customText.isEmpty()) {
            Map<String, Object> matchedGold = evalSamplesCache.stream()
                    .filter(s -> customText.equalsIgnoreCase(stringValue(s.get("text")).trim()))
                    .findFirst()
                    .orElse(null);
            BenchmarkLiveSampleResultResponse singleResult = evaluateSingleSample(
                    matchedGold != null ? stringValue(matchedGold.get("id")) : "CUSTOM-1",
                    matchedGold != null ? stringValue(matchedGold.get("primary_phenomenon")) : "custom",
                    customText,
                    asFieldMap(matchedGold != null ? matchedGold.get("fields") : null),
                    useLlm,
                    true
            );
            return buildAggregateResponse("custom", List.of(singleResult));
        }

        List<Map<String, Object>> targets = evalSamplesCache.stream()
                .filter(s -> "ALL".equals(phenomenonFilter)
                        || phenomenonFilter.equalsIgnoreCase(stringValue(s.get("primary_phenomenon"))))
                .toList();

        if (targets.isEmpty()) {
            throw new BadRequestException("Không tìm thấy mẫu kiểm định cho nhóm: " + phenomenonFilter, ErrorCode.COM_002);
        }

        List<BenchmarkLiveSampleResultResponse> results = new ArrayList<>(targets.size());
        for (Map<String, Object> sample : targets) {
            results.add(evaluateSingleSample(
                    stringValue(sample.get("id")),
                    stringValue(sample.get("primary_phenomenon")),
                    stringValue(sample.get("text")),
                    asFieldMap(sample.get("fields")),
                    useLlm,
                    targets.size() <= 10
            ));
        }

        return buildAggregateResponse(phenomenonFilter, results);
    }

    private BenchmarkLiveSampleResultResponse evaluateSingleSample(
            String id,
            String phenomenon,
            String text,
            Map<String, Object> goldFields,
            boolean useLlm,
            boolean includeExtraction
    ) {
        long startNs = System.nanoTime();
        ExtractResponse response = extractionService.extractSingle(
                ExtractRequest.builder()
                        .text(text)
                        .method(ExtractionMethod.M3_hybrid_ner_norm)
                        .useLlm(useLlm)
                        .build()
        );
        double latencyMs = round2((System.nanoTime() - startNs) / 1_000_000.0);

        Map<String, FieldResultResponse> predFields = response.getFields() != null ? response.getFields() : Map.of();
        List<BenchmarkFieldComparisonResponse> comparisons = new ArrayList<>(ALL_FIELD_NAMES.size());

        int comparableFields = 0;
        int matchedValues = 0;
        boolean allStatusMatched = true;
        boolean anyFalseFill = false;

        for (String fieldName : ALL_FIELD_NAMES) {
            FieldResultResponse pred = predFields.get(fieldName);
            String predStatus = pred != null && pred.getStatus() != null
                    ? pred.getStatus().name()
                    : FieldStatus.MISSING.name();
            Object predNorm = pred != null ? pred.getNormalizedValue() : null;

            if (goldFields == null) {
                comparisons.add(BenchmarkFieldComparisonResponse.builder()
                        .field(fieldName)
                        .goldStatus("N/A")
                        .goldNormalized(null)
                        .predStatus(predStatus)
                        .predNormalized(predNorm)
                        .statusMatched(true)
                        .valueMatched(true)
                        .build());
                continue;
            }

            Map<String, Object> goldField = asFieldMap(goldFields.get(fieldName));
            String goldStatus = goldField != null && goldField.get("status") != null
                    ? stringValue(goldField.get("status"))
                    : FieldStatus.MISSING.name();
            Object goldNorm = goldField != null ? goldField.get("normalized_value") : null;

            boolean statusMatch = goldStatus.equalsIgnoreCase(predStatus);
            if (!statusMatch) {
                allStatusMatched = false;
            }
            if (FieldStatus.MISSING.name().equalsIgnoreCase(goldStatus)
                    && !FieldStatus.MISSING.name().equalsIgnoreCase(predStatus)) {
                anyFalseFill = true;
            }

            boolean valueMatch = statusMatch && valuesEquivalent(fieldName, goldStatus, goldNorm, predNorm);
            comparableFields++;
            if (valueMatch) {
                matchedValues++;
            }

            comparisons.add(BenchmarkFieldComparisonResponse.builder()
                    .field(fieldName)
                    .goldStatus(goldStatus)
                    .goldNormalized(goldNorm)
                    .predStatus(predStatus)
                    .predNormalized(predNorm)
                    .statusMatched(statusMatch)
                    .valueMatched(valueMatch)
                    .build());
        }

        boolean recordExactMatch = goldFields != null && comparableFields > 0 && matchedValues == comparableFields;

        return BenchmarkLiveSampleResultResponse.builder()
                .id(id)
                .phenomenon(phenomenon)
                .text(text)
                .orderStatus(response.getOrderStatus())
                .matchedFields(matchedValues)
                .totalComparableFields(comparableFields)
                .recordExactMatch(recordExactMatch)
                .statusMatch(allStatusMatched)
                .falseFill(anyFalseFill)
                .latencyMs(latencyMs)
                .comparisons(comparisons)
                .extraction(includeExtraction ? response : null)
                .build();
    }

    private BenchmarkLiveEvalResponse buildAggregateResponse(
            String filter,
            List<BenchmarkLiveSampleResultResponse> results
    ) {
        int totalSamples = results.size();
        int recordExactCount = 0;
        int totalComparableFields = 0;
        int totalStatusMatched = 0;
        int totalValueMatched = 0;
        int totalGoldMissingFields = 0;
        int totalFalseFillFields = 0;
        double totalLatencyMs = 0.0;

        for (BenchmarkLiveSampleResultResponse item : results) {
            totalLatencyMs += item.getLatencyMs();
            if (item.isRecordExactMatch()) {
                recordExactCount++;
            }
            if (item.getTotalComparableFields() > 0 && item.getComparisons() != null) {
                for (BenchmarkFieldComparisonResponse cmp : item.getComparisons()) {
                    if ("N/A".equals(cmp.getGoldStatus())) {
                        continue;
                    }
                    totalComparableFields++;
                    if (cmp.isStatusMatched()) {
                        totalStatusMatched++;
                    }
                    if (cmp.isValueMatched()) {
                        totalValueMatched++;
                    }
                    if (FieldStatus.MISSING.name().equalsIgnoreCase(cmp.getGoldStatus())) {
                        totalGoldMissingFields++;
                        if (!FieldStatus.MISSING.name().equalsIgnoreCase(cmp.getPredStatus())) {
                            totalFalseFillFields++;
                        }
                    }
                }
            }
        }

        double recordExactRate = totalSamples > 0 ? round4((double) recordExactCount / totalSamples) : 0.0;
        double fieldStatusAcc = totalComparableFields > 0 ? round4((double) totalStatusMatched / totalComparableFields) : 0.0;
        double normExactMatch = totalComparableFields > 0 ? round4((double) totalValueMatched / totalComparableFields) : 0.0;
        double falseFillRate = totalGoldMissingFields > 0 ? round4((double) totalFalseFillFields / totalGoldMissingFields) : 0.0;
        double roundedTotalMs = round2(totalLatencyMs);
        double avgLatencyMs = totalSamples > 0 ? round2(totalLatencyMs / totalSamples) : 0.0;

        return BenchmarkLiveEvalResponse.builder()
                .engine(ExtractionMethod.M3_hybrid_ner_norm.name())
                .phenomenonFilter(filter)
                .totalSamples(totalSamples)
                .recordExactMatchCount(recordExactCount)
                .recordExactMatchRate(recordExactRate)
                .fieldStatusAccuracy(fieldStatusAcc)
                .normalizedExactMatch(normExactMatch)
                .falseFillRate(falseFillRate)
                .totalLatencyMs(roundedTotalMs)
                .avgLatencyMs(avgLatencyMs)
                .results(results)
                .build();
    }

    private boolean valuesEquivalent(String fieldName, String status, Object goldNorm, Object predNorm) {
        if (!FieldStatus.FOUND.name().equalsIgnoreCase(status)) {
            return true;
        }
        if (goldNorm == null && predNorm == null) {
            return true;
        }
        if (goldNorm == null || predNorm == null) {
            return false;
        }
        if (EntityLabel.QTY.name().equals(fieldName)) {
            return toIntegerOrNull(goldNorm) != null && Objects.equals(toIntegerOrNull(goldNorm), toIntegerOrNull(predNorm));
        }
        String g = normalizeComparableString(goldNorm.toString());
        String p = normalizeComparableString(predNorm.toString());
        if (g.equals(p)) {
            return true;
        }
        if (EntityLabel.ITEM.name().equals(fieldName)) {
            return stripCodePrefix(g).equals(stripCodePrefix(p));
        }
        if (EntityLabel.PRICE_NOTE.name().equals(fieldName)) {
            return g.replace(" ", "").equals(p.replace(" ", ""));
        }
        return false;
    }

    private String stripCodePrefix(String normalized) {
        int pipeIdx = normalized.indexOf('|');
        return pipeIdx >= 0 && pipeIdx + 1 < normalized.length()
                ? normalized.substring(pipeIdx + 1).trim()
                : normalized;
    }

    private String normalizeComparableString(String raw) {
        return Normalizer.normalize(raw, Normalizer.Form.NFC)
                .trim()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    private Integer toIntegerOrNull(Object val) {
        if (val instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(val.toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String normalizePhenomenonFilter(String raw) {
        if (raw == null || raw.isBlank()) {
            return "ALL";
        }
        return raw.trim();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asFieldMap(Object raw) {
        if (raw instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return null;
    }

    private String stringValue(Object raw) {
        return raw != null ? raw.toString() : "";
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private double round4(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }

    private Map<String, Object> readJsonMap(String classpathLocation) {
        try (InputStream is = new ClassPathResource(classpathLocation).getInputStream()) {
            return objectMapper.readValue(is, new TypeReference<>() {});
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load reference JSON map: " + classpathLocation, ex);
        }
    }

    private List<Map<String, Object>> readJsonList(String classpathLocation) {
        try (InputStream is = new ClassPathResource(classpathLocation).getInputStream()) {
            return objectMapper.readValue(is, new TypeReference<>() {});
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load reference JSON list: " + classpathLocation, ex);
        }
    }
}
