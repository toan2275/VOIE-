package com.example.voie.nlp;

import com.example.voie.entity.dto.request.ExtractTurnsRequest;
import com.example.voie.entity.dto.request.TurnInputRequest;
import com.example.voie.entity.dto.response.EvidenceSpanResponse;
import com.example.voie.entity.dto.response.ExtractionWarningResponse;
import com.example.voie.entity.dto.response.FieldResultResponse;
import com.example.voie.entity.dto.response.LineOrderItemResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;
import com.example.voie.entity.dto.response.OverrideHistoryResponse;
import com.example.voie.entity.dto.response.TurnExtractionResponse;
import com.example.voie.entity.enums.EntityLabel;
import com.example.voie.entity.enums.ExtractionMethod;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.entity.enums.SpanSourceMode;
import com.example.voie.utils.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Multi-turn Pancake conversation merger (BR-3.4):
 * Handles STAFF question context, multi-variant splitting inside 1 turn,
 * additions vs explicit attribute overrides (override_history),
 * silent conflict warnings for conflicting PHONE/ADDR, and CANCEL_INTENT.
 */
@Component
@RequiredArgsConstructor
public class MultiTurnOrderMerger {

    private static final Pattern OVERRIDE_CUE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(đổi\\s+sang|đổi\\s+thành|đổi\\s+lại|đổi|sửa\\s+lại|sửa|à\\s+thôi|thôi\\s+lấy|thay\\s+bằng|nhầm)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern ADD_ITEM_CUE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(thêm|lấy\\s+thêm|mua\\s+thêm|đặt\\s+thêm|kèm\\s+thêm)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private final HybridOrderExtractor extractor;

    public MultiTurnExtractResponse mergeConversation(
            ExtractTurnsRequest request,
            CatalogLexiconMatcher.Snapshot snapshot) {
        List<TurnInputRequest> inputs = request.getTurns() != null ? request.getTurns() : List.of();
        List<TurnExtractionResponse> turnResponses = new ArrayList<>();
        List<MutableLineItem> lineItemsState = new ArrayList<>();
        Map<EntityLabel, ScalarFieldState> orderScalars = new EnumMap<>(EntityLabel.class);
        List<OverrideHistoryResponse> overrideHistory = new ArrayList<>();
        List<ExtractionWarningResponse> conflictWarnings = new ArrayList<>();
        List<ExtractionWarningResponse> warnings = new ArrayList<>();

        String pendingStaffSlot = null;
        boolean cancelIntentDetected = false;
        EvidenceSpanResponse cancelEvidenceSpan = null;
        boolean returnIntentDetected = false;
        EvidenceSpanResponse returnEvidenceSpan = null;
        boolean exchangeIntentDetected = false;
        EvidenceSpanResponse exchangeEvidenceSpan = null;
        SpanSourceMode overallSpanMode = SpanSourceMode.ORIGINAL;

        for (int idx = 0; idx < inputs.size(); idx++) {
            TurnInputRequest input = inputs.get(idx);
            String turnId = input.getId() != null && !input.getId().isBlank() ? input.getId().trim() : "t" + (idx + 1);
            String sender = input.getSender() != null && !input.getSender().isBlank()
                    ? input.getSender().trim().toUpperCase(Locale.ROOT)
                    : "CUSTOMER";

            if ("STAFF".equals(sender) || "SYSTEM".equals(sender)) {
                String staffSlot = detectStaffExpectedSlot(input.getText());
                if (staffSlot != null) {
                    pendingStaffSlot = staffSlot;
                }
                turnResponses.add(TurnExtractionResponse.builder()
                        .id(turnId)
                        .sender(sender)
                        .text(input.getText())
                        .originalText(input.getText())
                        .spanSourceMode(SpanSourceMode.ORIGINAL)
                        .intent("STAFF_PROMPT")
                        .spans(List.of())
                        .fields(Map.of())
                        .build());
                continue;
            }

            HybridOrderExtractor.TurnAnalysis analysis = extractor.analyzeMessage(
                    input.getText(),
                    request.isUseLlm(),
                    request.getLlm(),
                    snapshot,
                    turnId,
                    pendingStaffSlot
            );
            pendingStaffSlot = null;

            if (analysis.spanSourceMode() == SpanSourceMode.NORMALIZED) {
                overallSpanMode = SpanSourceMode.NORMALIZED;
            }

            boolean isOverrideIntent = analysis.exchangeIntentDetected()
                    || OVERRIDE_CUE_PATTERN.matcher(analysis.originalText()).find();
            boolean isAddIntent = ADD_ITEM_CUE_PATTERN.matcher(analysis.originalText()).find() && !isOverrideIntent;
            String turnIntent;
            if (analysis.returnIntentDetected()) {
                turnIntent = "RETURN_INTENT";
                returnIntentDetected = true;
                returnEvidenceSpan = analysis.returnEvidenceSpan();
                cancelIntentDetected = false;
                cancelEvidenceSpan = null;
            } else if (analysis.exchangeIntentDetected()) {
                turnIntent = "EXCHANGE_INTENT";
                exchangeIntentDetected = true;
                exchangeEvidenceSpan = analysis.exchangeEvidenceSpan();
                cancelIntentDetected = false;
                cancelEvidenceSpan = null;
            } else if (analysis.cancelIntentDetected()) {
                turnIntent = "CANCEL_INTENT";
                cancelIntentDetected = true;
                cancelEvidenceSpan = analysis.cancelEvidenceSpan();
            } else {
                turnIntent = isOverrideIntent ? "CHANGE_REQUEST" : (isAddIntent ? "ADD_ITEM" : "ORDER_INTENT");
            }

            turnResponses.add(TurnExtractionResponse.builder()
                    .id(turnId)
                    .sender(sender)
                    .text(analysis.targetText())
                    .originalText(analysis.originalText())
                    .spanSourceMode(analysis.spanSourceMode())
                    .llmPreprocess(analysis.llmPreprocess())
                    .intent(turnIntent)
                    .cancelIntentDetected(analysis.cancelIntentDetected() ? true : null)
                    .cancelEvidenceSpan(analysis.cancelEvidenceSpan())
                    .spans(analysis.resolvedSpans())
                    .fields(analysis.fields())
                    .build());

            mergeLineItemsForTurn(
                    analysis,
                    turnId,
                    isAddIntent,
                    isOverrideIntent,
                    lineItemsState,
                    overrideHistory
            );

            mergeScalarOrderField(EntityLabel.NAME, analysis, turnId, false, orderScalars, overrideHistory, conflictWarnings);
            mergeScalarOrderField(EntityLabel.PHONE, analysis, turnId, isOverrideIntent, orderScalars, overrideHistory, conflictWarnings);
            mergeScalarOrderField(EntityLabel.ADDR, analysis, turnId, isOverrideIntent, orderScalars, overrideHistory, conflictWarnings);
            mergeScalarOrderField(EntityLabel.TIME, analysis, turnId, isOverrideIntent, orderScalars, overrideHistory, conflictWarnings);
            mergeScalarOrderField(EntityLabel.PRICE_NOTE, analysis, turnId, isOverrideIntent, orderScalars, overrideHistory, conflictWarnings);
        }

        List<LineOrderItemResponse> finalLines = new ArrayList<>();
        int totalKnownVnd = 0;
        boolean hasPricedLine = false;
        boolean anyOutOfStock = false;

        for (int idx = 0; idx < lineItemsState.size(); idx++) {
            MutableLineItem m = lineItemsState.get(idx);
            LineOrderItemResponse built = extractor.buildLinkedLineItem(
                    idx + 1,
                    m.turnId,
                    m.sku,
                    m.categoryCode,
                    m.rawItemText,
                    m.normalizedItemDisplay,
                    m.itemStatus,
                    m.colorCode,
                    m.colorDisplay,
                    m.colorStatus,
                    m.sizeCode,
                    m.sizeDisplay,
                    m.sizeStatus,
                    m.qty,
                    m.qtyStatus,
                    snapshot,
                    warnings
            );
            finalLines.add(built);
            if (Boolean.TRUE.equals(built.getOutOfStock())) {
                anyOutOfStock = true;
            }
            if (built.getLineTotalVnd() != null) {
                totalKnownVnd += built.getLineTotalVnd();
                hasPricedLine = true;
            }
        }

        Map<String, FieldResultResponse> mergedFields = buildMergedFields(lineItemsState, orderScalars);
        String orderStatus = extractor.computeOverallOrderStatus(
                mergedFields, finalLines, cancelIntentDetected, returnIntentDetected);
        warnings = extractor.buildStandardWarnings(
                mergedFields, cancelIntentDetected, returnIntentDetected, exchangeIntentDetected, warnings);

        return MultiTurnExtractResponse.builder()
                .method(ExtractionMethod.M3_hybrid_ner_norm)
                .spanSourceMode(overallSpanMode)
                .orderStatus(orderStatus)
                .cancelIntentDetected(cancelIntentDetected)
                .cancelEvidenceSpan(cancelEvidenceSpan)
                .returnIntentDetected(returnIntentDetected)
                .returnEvidenceSpan(returnEvidenceSpan)
                .exchangeIntentDetected(exchangeIntentDetected)
                .exchangeEvidenceSpan(exchangeEvidenceSpan)
                .estimatedTotalVnd(hasPricedLine ? totalKnownVnd : null)
                .outOfStock(anyOutOfStock)
                .turns(turnResponses)
                .fields(mergedFields)
                .lineItems(finalLines)
                .overrideHistory(overrideHistory)
                .conflictWarnings(conflictWarnings)
                .warnings(warnings)
                .build();
    }

    private void mergeLineItemsForTurn(
            HybridOrderExtractor.TurnAnalysis analysis,
            String turnId,
            boolean isAddIntent,
            boolean isOverrideIntent,
            List<MutableLineItem> state,
            List<OverrideHistoryResponse> overrides) {
        boolean hasItemInTurn = analysis.matchedItemStatus() != FieldStatus.MISSING;
        List<HybridOrderExtractor.VariantSlice> slices = analysis.variantSlices();

        if (hasItemInTurn) {
            if (slices.size() >= 2) {
                if (isOverrideIntent && !isAddIntent && !state.isEmpty()) {
                    MutableLineItem removed = state.remove(state.size() - 1);
                    recordOverride(overrides, "LINE_ITEM", removed.summary(),
                            analysis.matchedItemText() + " (" + slices.size() + " phân loại)", turnId, analysis.originalText());
                }
                for (HybridOrderExtractor.VariantSlice slice : slices) {
                    state.add(MutableLineItem.fromAnalysisAndSlice(analysis, turnId, slice));
                }
                return;
            }

            HybridOrderExtractor.VariantSlice singleSlice = slices.isEmpty() ? null : slices.get(0);
            MutableLineItem active = state.isEmpty() ? null : state.get(state.size() - 1);
            boolean sameProductFamily = active != null && isSameItemTarget(active, analysis);

            boolean shouldAppend = state.isEmpty()
                    || isAddIntent
                    || (!isOverrideIntent && active.itemStatus != FieldStatus.MISSING && !sameProductFamily);

            if (shouldAppend) {
                state.add(MutableLineItem.fromAnalysisAndSlice(analysis, turnId, singleSlice));
            } else {
                updateExistingLineItem(active, analysis, singleSlice, turnId, overrides);
            }
            return;
        }

        if (slices.isEmpty()) {
            if (analysis.exchangeIntentDetected() && !isAddIntent && !state.isEmpty()) {
                MutableLineItem cleared = state.remove(state.size() - 1);
                recordOverride(overrides, "ITEM", cleared.summary(),
                        "Khách muốn đổi sang mẫu khác (chờ chọn mẫu)", turnId, analysis.originalText());
            }
            return;
        }
        if (state.isEmpty()) {
            for (HybridOrderExtractor.VariantSlice slice : slices) {
                MutableLineItem item = MutableLineItem.empty(turnId);
                applySliceToLine(item, slice, turnId, analysis.originalText(), analysis.fields(), overrides);
                state.add(item);
            }
            return;
        }

        MutableLineItem active = state.get(state.size() - 1);
        if (slices.size() >= 2) {
            if (isOverrideIntent || (active.colorStatus == FieldStatus.MISSING && active.sizeStatus == FieldStatus.MISSING)) {
                state.remove(state.size() - 1);
                for (HybridOrderExtractor.VariantSlice slice : slices) {
                    MutableLineItem clone = active.copyIdentityForNewSlice(turnId);
                    applySliceToLine(clone, slice, turnId, analysis.originalText(), analysis.fields(), overrides);
                    state.add(clone);
                }
            } else {
                for (HybridOrderExtractor.VariantSlice slice : slices) {
                    MutableLineItem clone = active.copyIdentityForNewSlice(turnId);
                    applySliceToLine(clone, slice, turnId, analysis.originalText(), analysis.fields(), List.of());
                    state.add(clone);
                }
            }
            return;
        }

        applySliceToLine(active, slices.get(0), turnId, analysis.originalText(), analysis.fields(), overrides);
    }

    private void updateExistingLineItem(
            MutableLineItem target,
            HybridOrderExtractor.TurnAnalysis analysis,
            HybridOrderExtractor.VariantSlice slice,
            String turnId,
            List<OverrideHistoryResponse> overrides) {
        if (!Objects.equals(target.normalizedItemDisplay, analysis.matchedItemNormalized())
                && target.rawItemText != null
                && !target.rawItemText.equalsIgnoreCase(analysis.matchedItemText())) {
            recordOverride(overrides, "ITEM",
                    target.normalizedItemDisplay != null ? target.normalizedItemDisplay : target.rawItemText,
                    analysis.matchedItemNormalized() != null ? analysis.matchedItemNormalized() : analysis.matchedItemText(),
                    turnId,
                    analysis.originalText());
        }
        target.turnId = turnId;
        target.sku = analysis.matchedItemSku();
        target.categoryCode = analysis.matchedItemCategoryCode();
        target.rawItemText = analysis.matchedItemText();
        target.normalizedItemDisplay = analysis.matchedItemNormalized();
        target.itemStatus = analysis.matchedItemStatus();
        target.itemAmbiguousReason = analysis.matchedItemAmbiguousReason();

        FieldResultResponse itemField = analysis.fields().get("ITEM");
        if (itemField != null) {
            target.itemEvidence = itemField.getEvidenceSpans();
        }
        if (slice != null) {
            applySliceToLine(target, slice, turnId, analysis.originalText(), analysis.fields(), overrides);
        }
    }

    private void applySliceToLine(
            MutableLineItem target,
            HybridOrderExtractor.VariantSlice slice,
            String turnId,
            String rawText,
            Map<String, FieldResultResponse> turnFields,
            List<OverrideHistoryResponse> overrides) {
        if (slice.colorStatus() != FieldStatus.MISSING) {
            if (target.colorStatus != FieldStatus.MISSING && !Objects.equals(target.colorDisplay, slice.colorDisplay())) {
                recordOverride(overrides, "ATTR_COLOR", target.colorDisplay, slice.colorDisplay(), turnId, rawText);
            }
            target.colorCode = slice.colorCode();
            target.colorDisplay = slice.colorDisplay();
            target.colorStatus = slice.colorStatus();
            target.colorAmbiguousReason = slice.colorAmbiguousReason();
            if (turnFields.get("ATTR_COLOR") != null) {
                target.colorEvidence = turnFields.get("ATTR_COLOR").getEvidenceSpans();
            }
        }
        if (slice.sizeStatus() != FieldStatus.MISSING) {
            if (target.sizeStatus != FieldStatus.MISSING && !Objects.equals(target.sizeDisplay, slice.sizeDisplay())) {
                recordOverride(overrides, "ATTR_SIZE", target.sizeDisplay, slice.sizeDisplay(), turnId, rawText);
            }
            target.sizeCode = slice.sizeCode();
            target.sizeDisplay = slice.sizeDisplay();
            target.sizeStatus = slice.sizeStatus();
            target.sizeAmbiguousReason = slice.sizeAmbiguousReason();
            if (turnFields.get("ATTR_SIZE") != null) {
                target.sizeEvidence = turnFields.get("ATTR_SIZE").getEvidenceSpans();
            }
        }
        if (slice.qtyStatus() != FieldStatus.MISSING && slice.qty() != null) {
            if (target.qty != null && !Objects.equals(target.qty, slice.qty())) {
                recordOverride(overrides, "QTY", String.valueOf(target.qty), String.valueOf(slice.qty()), turnId, rawText);
            }
            target.qty = slice.qty();
            target.qtyStatus = slice.qtyStatus();
            if (turnFields.get("QTY") != null) {
                target.qtyEvidence = turnFields.get("QTY").getEvidenceSpans();
            }
        }
    }

    private boolean isSameItemTarget(MutableLineItem existing, HybridOrderExtractor.TurnAnalysis incoming) {
        if (existing.sku != null && incoming.matchedItemSku() != null) {
            return existing.sku.equalsIgnoreCase(incoming.matchedItemSku());
        }
        if (existing.categoryCode != null && incoming.matchedItemCategoryCode() != null) {
            return existing.categoryCode.equalsIgnoreCase(incoming.matchedItemCategoryCode());
        }
        return existing.itemStatus == FieldStatus.AMBIGUOUS || incoming.matchedItemStatus() == FieldStatus.AMBIGUOUS;
    }

    private void mergeScalarOrderField(
            EntityLabel label,
            HybridOrderExtractor.TurnAnalysis analysis,
            String turnId,
            boolean isOverrideIntent,
            Map<EntityLabel, ScalarFieldState> scalars,
            List<OverrideHistoryResponse> overrides,
            List<ExtractionWarningResponse> conflicts) {
        FieldResultResponse incoming = analysis.fields().get(label.name());
        if (incoming == null || incoming.getStatus() == FieldStatus.MISSING) {
            return;
        }
        ScalarFieldState current = scalars.get(label);
        if (current == null) {
            scalars.put(label, new ScalarFieldState(
                    incoming.getValue(),
                    incoming.getNormalizedValue(),
                    incoming.getStatus(),
                    incoming.getAmbiguousReason(),
                    new ArrayList<>(incoming.getEvidenceSpans() != null ? incoming.getEvidenceSpans() : List.of())
            ));
            return;
        }

        String oldNorm = current.normalizedValue != null ? current.normalizedValue.toString() : current.value;
        String newNorm = incoming.getNormalizedValue() != null ? incoming.getNormalizedValue().toString() : incoming.getValue();
        boolean changed = !Objects.equals(oldNorm, newNorm);

        if (changed) {
            if (isOverrideIntent || label == EntityLabel.NAME || label == EntityLabel.TIME || label == EntityLabel.PRICE_NOTE) {
                recordOverride(overrides, label.name(), oldNorm, newNorm, turnId, analysis.originalText());
            } else if (label == EntityLabel.PHONE || label == EntityLabel.ADDR) {
                conflicts.add(ExtractionWarningResponse.builder()
                        .field(label.name())
                        .level("WARNING")
                        .status(FieldStatus.AMBIGUOUS)
                        .message("Phát hiện " + label.name() + " mới (" + newNorm + ") khác với giá trị trước đó ("
                                + oldNorm + ") mà không có từ khóa đổi ý — giữ giá trị mới nhất để CSKH xác nhận lại.")
                        .build());
            }
        }

        current.value = incoming.getValue();
        current.normalizedValue = incoming.getNormalizedValue();
        current.status = incoming.getStatus();
        current.ambiguousReason = incoming.getAmbiguousReason();
        if (incoming.getEvidenceSpans() != null) {
            current.evidenceSpans = new ArrayList<>(incoming.getEvidenceSpans());
        }
    }

    private Map<String, FieldResultResponse> buildMergedFields(
            List<MutableLineItem> lines,
            Map<EntityLabel, ScalarFieldState> scalars) {
        Map<String, FieldResultResponse> merged = new LinkedHashMap<>();
        MutableLineItem primaryLine = lines.isEmpty() ? null : lines.get(0);

        merged.put("ITEM", primaryLine != null
                ? FieldResultResponse.builder()
                        .value(primaryLine.rawItemText)
                        .normalizedValue(primaryLine.normalizedItemDisplay)
                        .status(primaryLine.itemStatus)
                        .ambiguousReason(primaryLine.itemAmbiguousReason)
                        .evidenceSpans(primaryLine.itemEvidence)
                        .build()
                : missingField());

        merged.put("ATTR_COLOR", primaryLine != null
                ? FieldResultResponse.builder()
                        .value(primaryLine.colorDisplay)
                        .normalizedValue(primaryLine.colorDisplay)
                        .status(primaryLine.colorStatus)
                        .ambiguousReason(primaryLine.colorAmbiguousReason)
                        .evidenceSpans(primaryLine.colorEvidence)
                        .build()
                : missingField());

        merged.put("ATTR_SIZE", primaryLine != null
                ? FieldResultResponse.builder()
                        .value(primaryLine.sizeDisplay)
                        .normalizedValue(primaryLine.sizeCode)
                        .status(primaryLine.sizeStatus)
                        .ambiguousReason(primaryLine.sizeAmbiguousReason)
                        .evidenceSpans(primaryLine.sizeEvidence)
                        .build()
                : missingField());

        if (primaryLine != null && primaryLine.qtyStatus == FieldStatus.FOUND) {
            int totalQty = lines.stream().filter(l -> l.qty != null).mapToInt(l -> l.qty).sum();
            merged.put("QTY", FieldResultResponse.builder()
                    .value(String.valueOf(totalQty))
                    .normalizedValue(totalQty)
                    .status(FieldStatus.FOUND)
                    .evidenceSpans(primaryLine.qtyEvidence)
                    .build());
        } else {
            merged.put("QTY", missingField());
        }

        for (EntityLabel scalarLabel : List.of(EntityLabel.NAME, EntityLabel.PHONE, EntityLabel.ADDR, EntityLabel.TIME, EntityLabel.PRICE_NOTE)) {
            ScalarFieldState s = scalars.get(scalarLabel);
            merged.put(scalarLabel.name(), s != null
                    ? FieldResultResponse.builder()
                            .value(s.value)
                            .normalizedValue(s.normalizedValue)
                            .status(s.status)
                            .ambiguousReason(s.ambiguousReason)
                            .evidenceSpans(s.evidenceSpans)
                            .build()
                    : missingField());
        }

        return merged;
    }

    private FieldResultResponse missingField() {
        return FieldResultResponse.builder()
                .value(null)
                .normalizedValue(null)
                .status(FieldStatus.MISSING)
                .evidenceSpans(List.of())
                .build();
    }

    private String detectStaffExpectedSlot(String staffMessage) {
        String lookup = TextUtils.normalizeLookup(staffMessage);
        if (lookup.contains("size") || lookup.contains("co nao") || lookup.contains("chieu cao")) return "ATTR_SIZE";
        if (lookup.contains("mau nao") || lookup.contains("mau gi") || lookup.contains("tong mau")) return "ATTR_COLOR";
        if (lookup.contains("so luong") || lookup.contains("may chiec") || lookup.contains("may cai")) return "QTY";
        if (lookup.contains("so dien thoai") || lookup.contains("sdt")) return "PHONE";
        if (lookup.contains("dia chi")) return "ADDR";
        if (lookup.contains("mau ao") || lookup.contains("ao nao")) return "ITEM";
        return null;
    }

    private void recordOverride(
            List<OverrideHistoryResponse> list,
            String field,
            String oldVal,
            String newVal,
            String turnId,
            String reason) {
        list.add(OverrideHistoryResponse.builder()
                .field(field)
                .oldValue(oldVal)
                .newValue(newVal)
                .turnId(turnId)
                .turnText(reason)
                .build());
    }

    private static final class ScalarFieldState {
        String value;
        Object normalizedValue;
        FieldStatus status;
        String ambiguousReason;
        List<EvidenceSpanResponse> evidenceSpans;

        ScalarFieldState(String value, Object normalizedValue, FieldStatus status, String ambiguousReason, List<EvidenceSpanResponse> evidenceSpans) {
            this.value = value;
            this.normalizedValue = normalizedValue;
            this.status = status;
            this.ambiguousReason = ambiguousReason;
            this.evidenceSpans = evidenceSpans;
        }
    }

    private static final class MutableLineItem {
        String turnId;
        String sku;
        String categoryCode;
        String rawItemText;
        String normalizedItemDisplay;
        FieldStatus itemStatus = FieldStatus.MISSING;
        String itemAmbiguousReason;
        List<EvidenceSpanResponse> itemEvidence = List.of();

        String colorCode;
        String colorDisplay;
        FieldStatus colorStatus = FieldStatus.MISSING;
        String colorAmbiguousReason;
        List<EvidenceSpanResponse> colorEvidence = List.of();

        String sizeCode;
        String sizeDisplay;
        FieldStatus sizeStatus = FieldStatus.MISSING;
        String sizeAmbiguousReason;
        List<EvidenceSpanResponse> sizeEvidence = List.of();

        Integer qty;
        FieldStatus qtyStatus = FieldStatus.MISSING;
        List<EvidenceSpanResponse> qtyEvidence = List.of();

        static MutableLineItem empty(String turnId) {
            MutableLineItem item = new MutableLineItem();
            item.turnId = turnId;
            return item;
        }

        static MutableLineItem fromAnalysisAndSlice(
                HybridOrderExtractor.TurnAnalysis analysis,
                String turnId,
                HybridOrderExtractor.VariantSlice slice) {
            MutableLineItem item = new MutableLineItem();
            item.turnId = turnId;
            item.sku = analysis.matchedItemSku();
            item.categoryCode = analysis.matchedItemCategoryCode();
            item.rawItemText = analysis.matchedItemText();
            item.normalizedItemDisplay = analysis.matchedItemNormalized();
            item.itemStatus = analysis.matchedItemStatus();
            item.itemAmbiguousReason = analysis.matchedItemAmbiguousReason();
            if (analysis.fields().get("ITEM") != null) {
                item.itemEvidence = analysis.fields().get("ITEM").getEvidenceSpans();
            }
            if (slice != null) {
                item.colorCode = slice.colorCode();
                item.colorDisplay = slice.colorDisplay();
                item.colorStatus = slice.colorStatus();
                item.colorAmbiguousReason = slice.colorAmbiguousReason();
                if (analysis.fields().get("ATTR_COLOR") != null) {
                    item.colorEvidence = analysis.fields().get("ATTR_COLOR").getEvidenceSpans();
                }
                item.sizeCode = slice.sizeCode();
                item.sizeDisplay = slice.sizeDisplay();
                item.sizeStatus = slice.sizeStatus();
                item.sizeAmbiguousReason = slice.sizeAmbiguousReason();
                if (analysis.fields().get("ATTR_SIZE") != null) {
                    item.sizeEvidence = analysis.fields().get("ATTR_SIZE").getEvidenceSpans();
                }
                item.qty = slice.qty();
                item.qtyStatus = slice.qtyStatus();
                if (analysis.fields().get("QTY") != null) {
                    item.qtyEvidence = analysis.fields().get("QTY").getEvidenceSpans();
                }
            }
            return item;
        }

        MutableLineItem copyIdentityForNewSlice(String newTurnId) {
            MutableLineItem clone = new MutableLineItem();
            clone.turnId = newTurnId;
            clone.sku = this.sku;
            clone.categoryCode = this.categoryCode;
            clone.rawItemText = this.rawItemText;
            clone.normalizedItemDisplay = this.normalizedItemDisplay;
            clone.itemStatus = this.itemStatus;
            clone.itemAmbiguousReason = this.itemAmbiguousReason;
            clone.itemEvidence = this.itemEvidence;
            return clone;
        }

        String summary() {
            return (normalizedItemDisplay != null ? normalizedItemDisplay : rawItemText)
                    + (colorDisplay != null ? " " + colorDisplay : "")
                    + (sizeDisplay != null ? " " + sizeDisplay : "");
        }
    }
}
