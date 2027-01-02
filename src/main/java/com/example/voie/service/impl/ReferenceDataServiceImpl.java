package com.example.voie.service.impl;

import com.example.voie.service.ReferenceDataService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReferenceDataServiceImpl implements ReferenceDataService {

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

    private Map<String, Object> conversationsCache = Map.of();
    private List<Map<String, Object>> evalSamplesCache = List.of();

    @PostConstruct
    void initReferenceData() {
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

    private String stringValue(Object raw) {
        return raw != null ? raw.toString() : "";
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
