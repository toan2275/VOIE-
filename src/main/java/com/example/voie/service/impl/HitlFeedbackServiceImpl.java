package com.example.voie.service.impl;

import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.DraftOrderItem;
import com.example.voie.entity.HitlFeedback;
import com.example.voie.entity.dto.request.CreateHitlFeedbackRequest;
import com.example.voie.entity.dto.request.ExportHitlDatasetRequest;
import com.example.voie.entity.dto.response.HitlFeedbackExportResponse;
import com.example.voie.entity.dto.response.HitlFeedbackResponse;
import com.example.voie.entity.dto.response.HitlFeedbackSummaryResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.repository.DraftOrderRepository;
import com.example.voie.repository.HitlFeedbackRepository;
import com.example.voie.security.SecurityUtils;
import com.example.voie.service.AuditLogService;
import com.example.voie.service.HitlFeedbackService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class HitlFeedbackServiceImpl implements HitlFeedbackService {

    private final HitlFeedbackRepository hitlFeedbackRepository;
    private final DraftOrderRepository draftOrderRepository;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<HitlFeedbackResponse> getFeedbacks(Boolean exportedOnly, String keyword, Pageable pageable) {
        String cleanKeyword = trimToNull(keyword);
        Page<HitlFeedback> page = hitlFeedbackRepository.searchFeedbacks(exportedOnly, cleanKeyword, pageable);
        List<HitlFeedbackResponse> content = page.getContent().stream()
                .map(this::toResponse)
                .toList();
        return PageResponse.from(page, content);
    }

    @Override
    @Transactional(readOnly = true)
    public HitlFeedbackSummaryResponse getSummary() {
        List<HitlFeedback> all = hitlFeedbackRepository.findAll();
        long total = all.size();
        long exported = 0L;
        Map<String, Long> fieldCounts = new LinkedHashMap<>();
        Map<String, Long> engineCounts = new LinkedHashMap<>();

        for (HitlFeedback fb : all) {
            if (Boolean.TRUE.equals(fb.getExportedToDataset())) {
                exported++;
            }
            String engine = isNonBlank(fb.getEngineUsed()) ? fb.getEngineUsed().trim() : "M3_hybrid_ner_norm";
            engineCounts.put(engine, engineCounts.getOrDefault(engine, 0L) + 1L);

            for (String token : parseFieldTokens(fb.getCorrectedFields())) {
                fieldCounts.put(token, fieldCounts.getOrDefault(token, 0L) + 1L);
            }
        }

        Map<String, Long> sortedFields = new LinkedHashMap<>();
        fieldCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> sortedFields.put(e.getKey(), e.getValue()));

        return HitlFeedbackSummaryResponse.builder()
                .totalCount(total)
                .pendingExportCount(total - exported)
                .exportedCount(exported)
                .fieldErrorBreakdown(sortedFields)
                .engineBreakdown(engineCounts)
                .build();
    }

    @Override
    @Transactional
    public HitlFeedbackResponse recordFeedback(CreateHitlFeedbackRequest request) {
        DraftOrder draftOrder = null;
        if (isNonBlank(request.getDraftOrderId())) {
            draftOrder = draftOrderRepository.findById(request.getDraftOrderId().trim())
                    .orElseThrow(() -> new NotFoundException(ErrorCode.ORD_001));
        }

        String reviewer = resolveReviewer();
        String normalizedFields = normalizeCorrectedFields(request.getCorrectedFields());
        String engine = isNonBlank(request.getEngineUsed())
                ? truncate(request.getEngineUsed().trim(), 50)
                : "M3_hybrid_ner_norm";

        HitlFeedback entity = HitlFeedback.builder()
                .draftOrder(draftOrder)
                .rawText(truncate(request.getRawText().trim(), 4000))
                .engineUsed(engine)
                .predictedJson(truncate(trimToNull(request.getPredictedJson()), 4000))
                .correctedJson(truncate(trimToNull(request.getCorrectedJson()), 4000))
                .correctedFields(truncate(normalizedFields, 500))
                .reviewedBy(reviewer)
                .exportedToDataset(false)
                .build();

        HitlFeedback saved = hitlFeedbackRepository.save(entity);
        auditLogService.record(
                "HITL",
                "RECORD_FEEDBACK",
                "HitlFeedback",
                saved.getId(),
                "Ghi nhận mẫu HITL feedback (" + firstNonBlank(normalizedFields, "CHUNG") + ")",
                null,
                Map.of(
                        "id", saved.getId(),
                        "corrected_fields", firstNonBlank(normalizedFields, ""),
                        "engine_used", engine
                )
        );
        return toResponse(saved);
    }

    @Override
    public OrderEditSnapshot snapshotOrder(DraftOrder order) {
        if (order == null) {
            return new OrderEditSnapshot(null, null, null, null, null, List.of());
        }
        List<OrderItemSnapshot> items = new ArrayList<>();
        if (order.getItems() != null) {
            for (DraftOrderItem item : order.getItems()) {
                items.add(new OrderItemSnapshot(
                        trimToNull(item.getSku()),
                        trimToNull(item.getColor()),
                        trimToNull(item.getSize()),
                        item.getQuantity()
                ));
            }
        }
        return new OrderEditSnapshot(
                trimToNull(order.getCustomerName()),
                trimToNull(order.getPhone()),
                trimToNull(order.getShippingAddress()),
                trimToNull(order.getDeliveryTime()),
                trimToNull(order.getPriceNote()),
                items
        );
    }

    @Override
    @Transactional
    public void captureDraftOrderCorrection(OrderEditSnapshot before, DraftOrder afterOrder) {
        if (before == null || afterOrder == null) {
            return;
        }
        OrderEditSnapshot after = snapshotOrder(afterOrder);
        Set<String> changedFields = new LinkedHashSet<>();

        if (!Objects.equals(normalizeCompare(before.customerName()), normalizeCompare(after.customerName()))) {
            changedFields.add("NAME");
        }
        if (!Objects.equals(normalizeCompare(before.phone()), normalizeCompare(after.phone()))) {
            changedFields.add("PHONE");
        }
        if (!Objects.equals(normalizeCompare(before.shippingAddress()), normalizeCompare(after.shippingAddress()))) {
            changedFields.add("ADDR");
        }
        if (!Objects.equals(normalizeCompare(before.deliveryTime()), normalizeCompare(after.deliveryTime()))) {
            changedFields.add("TIME");
        }
        if (!Objects.equals(normalizeCompare(before.priceNote()), normalizeCompare(after.priceNote()))) {
            changedFields.add("PRICE_NOTE");
        }
        compareOrderItems(before.items(), after.items(), changedFields);

        if (changedFields.isEmpty()) {
            return;
        }

        String rawText = isNonBlank(afterOrder.getRawMessage())
                ? afterOrder.getRawMessage().trim()
                : "Chỉnh sửa đơn " + afterOrder.getOrderCode();
        String engineUsed = isNonBlank(afterOrder.getExtractionEngine())
                ? truncate(afterOrder.getExtractionEngine().trim(), 50)
                : "M3_hybrid_ner_norm";

        HitlFeedback entity = HitlFeedback.builder()
                .draftOrder(afterOrder)
                .rawText(truncate(rawText, 4000))
                .engineUsed(engineUsed)
                .predictedJson(truncate(serializeSnapshot(before), 4000))
                .correctedJson(truncate(serializeSnapshot(after), 4000))
                .correctedFields(truncate(String.join(",", changedFields), 500))
                .reviewedBy(resolveReviewer())
                .exportedToDataset(false)
                .build();

        hitlFeedbackRepository.save(entity);
    }

    @Override
    @Transactional
    public HitlFeedbackExportResponse exportDataset(ExportHitlDatasetRequest request) {
        boolean includeAlreadyExported = request != null && Boolean.TRUE.equals(request.getIncludeAlreadyExported());
        boolean markExported = request == null || !Boolean.FALSE.equals(request.getMarkExported());
        List<String> requestedIds = request != null && request.getIds() != null
                ? request.getIds().stream().filter(this::isNonBlank).map(String::trim).toList()
                : List.of();

        List<HitlFeedback> targets;
        if (!requestedIds.isEmpty()) {
            targets = hitlFeedbackRepository.findByIdInOrderByCreatedAtAsc(requestedIds);
        } else if (includeAlreadyExported) {
            targets = hitlFeedbackRepository.findAllByOrderByCreatedAtAsc();
        } else {
            targets = hitlFeedbackRepository.findByExportedToDatasetOrderByCreatedAtAsc(false);
        }

        List<String> lines = new ArrayList<>(targets.size());
        List<HitlFeedback> toMark = new ArrayList<>();

        for (HitlFeedback item : targets) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", item.getId());
            row.put("draft_order_id", item.getDraftOrder() != null ? item.getDraftOrder().getId() : null);
            row.put("draft_order_code", item.getDraftOrder() != null ? item.getDraftOrder().getOrderCode() : null);
            row.put("text", item.getRawText());
            row.put("engine", item.getEngineUsed());
            row.put("predicted", tryParseJsonOrString(item.getPredictedJson()));
            row.put("corrected", tryParseJsonOrString(item.getCorrectedJson()));
            row.put("corrected_fields", parseFieldTokens(item.getCorrectedFields()));
            row.put("reviewed_by", item.getReviewedBy());
            row.put("created_at", item.getCreatedAt() != null ? item.getCreatedAt().toString() : null);
            try {
                lines.add(objectMapper.writeValueAsString(row));
            } catch (Exception ex) {
                log.warn("Failed serializing HITL sample {}: {}", item.getId(), ex.getMessage());
            }
            if (markExported && !Boolean.TRUE.equals(item.getExportedToDataset())) {
                item.setExportedToDataset(true);
                toMark.add(item);
            }
        }

        if (!toMark.isEmpty()) {
            hitlFeedbackRepository.saveAll(toMark);
        }

        if (!targets.isEmpty()) {
            auditLogService.record(
                    "HITL",
                    "EXPORT_DATASET",
                    "HitlFeedback",
                    null,
                    "Xuất " + targets.size() + " mẫu HITL thành dataset JSONL",
                    null,
                    Map.of("exported_count", targets.size(), "marked_exported", markExported)
            );
        }

        return HitlFeedbackExportResponse.builder()
                .exportedCount(targets.size())
                .filename("voie_hitl_dataset_" + LocalDate.now() + ".jsonl")
                .markedExported(markExported)
                .jsonlContent(String.join("\n", lines))
                .build();
    }

    @Override
    @Transactional
    public void deleteFeedback(String id) {
        HitlFeedback entity = hitlFeedbackRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy mẫu HITL feedback", ErrorCode.COM_004));
        hitlFeedbackRepository.delete(entity);
        auditLogService.record(
                "HITL",
                "DELETE_FEEDBACK",
                "HitlFeedback",
                id,
                "Xóa mẫu HITL feedback " + id,
                Map.of("raw_text", truncate(entity.getRawText(), 120)),
                null
        );
    }

    private void compareOrderItems(
            List<OrderItemSnapshot> beforeItems,
            List<OrderItemSnapshot> afterItems,
            Set<String> changedFields) {
        int max = Math.max(beforeItems.size(), afterItems.size());
        for (int i = 0; i < max; i++) {
            OrderItemSnapshot b = i < beforeItems.size() ? beforeItems.get(i) : null;
            OrderItemSnapshot a = i < afterItems.size() ? afterItems.get(i) : null;
            if (b == null || a == null) {
                changedFields.add("ITEM");
                if ((a != null && isNonBlank(a.color())) || (b != null && isNonBlank(b.color()))) {
                    changedFields.add("ATTR_COLOR");
                }
                if ((a != null && isNonBlank(a.size())) || (b != null && isNonBlank(b.size()))) {
                    changedFields.add("ATTR_SIZE");
                }
                if ((a != null && a.quantity() != null) || (b != null && b.quantity() != null)) {
                    changedFields.add("QTY");
                }
                continue;
            }
            if (!Objects.equals(normalizeUpper(b.sku()), normalizeUpper(a.sku()))) {
                changedFields.add("ITEM");
            }
            if (!Objects.equals(normalizeUpper(b.color()), normalizeUpper(a.color()))) {
                changedFields.add("ATTR_COLOR");
            }
            if (!Objects.equals(normalizeUpper(b.size()), normalizeUpper(a.size()))) {
                changedFields.add("ATTR_SIZE");
            }
            if (!Objects.equals(b.quantity(), a.quantity())) {
                changedFields.add("QTY");
            }
        }
    }

    private String serializeSnapshot(OrderEditSnapshot snapshot) {
        try {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("customer_name", snapshot.customerName());
            map.put("phone", snapshot.phone());
            map.put("shipping_address", snapshot.shippingAddress());
            map.put("delivery_time", snapshot.deliveryTime());
            map.put("price_note", snapshot.priceNote());
            map.put("items", snapshot.items());
            return objectMapper.writeValueAsString(map);
        } catch (Exception ex) {
            return null;
        }
    }

    private Object tryParseJsonOrString(String json) {
        if (!isNonBlank(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception ex) {
            return json;
        }
    }

    private HitlFeedbackResponse toResponse(HitlFeedback entity) {
        DraftOrder order = entity.getDraftOrder();
        return HitlFeedbackResponse.builder()
                .id(entity.getId())
                .draftOrderId(order != null ? order.getId() : null)
                .draftOrderCode(order != null ? order.getOrderCode() : null)
                .rawText(entity.getRawText())
                .engineUsed(entity.getEngineUsed())
                .predictedJson(entity.getPredictedJson())
                .correctedJson(entity.getCorrectedJson())
                .correctedFields(entity.getCorrectedFields())
                .reviewedBy(entity.getReviewedBy())
                .exportedToDataset(Boolean.TRUE.equals(entity.getExportedToDataset()))
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private List<String> parseFieldTokens(String raw) {
        if (!isNonBlank(raw)) {
            return List.of();
        }
        String cleaned = raw.replace("[", "").replace("]", "").replace("\"", "");
        List<String> result = new ArrayList<>();
        for (String token : cleaned.split(",")) {
            String trimmed = token.trim().toUpperCase(Locale.ROOT);
            if (!trimmed.isEmpty() && !result.contains(trimmed)) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private String normalizeCorrectedFields(String raw) {
        List<String> tokens = parseFieldTokens(raw);
        return tokens.isEmpty() ? null : tokens.stream().collect(Collectors.joining(","));
    }

    private String resolveReviewer() {
        String current = SecurityUtils.getCurrentUsername();
        return isNonBlank(current) ? truncate(current.trim(), 50) : "staff";
    }

    private String normalizeCompare(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private String normalizeUpper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    private String trimToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private String firstNonBlank(String primary, String fallback) {
        return isNonBlank(primary) ? primary.trim() : fallback;
    }

    private String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }
}
