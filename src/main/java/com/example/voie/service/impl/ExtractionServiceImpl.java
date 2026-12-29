package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.ExtractRequest;
import com.example.voie.entity.dto.request.ExtractTurnsRequest;
import com.example.voie.entity.dto.response.ExtractResponse;
import com.example.voie.entity.dto.response.ExtractionWarningResponse;
import com.example.voie.entity.dto.response.LineOrderItemResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;
import com.example.voie.entity.enums.ExtractionMethod;
import com.example.voie.nlp.CatalogLexiconMatcher;
import com.example.voie.nlp.HybridOrderExtractor;
import com.example.voie.nlp.MultiTurnOrderMerger;
import com.example.voie.service.ExtractionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExtractionServiceImpl implements ExtractionService {

    private final CatalogLexiconMatcher catalogMatcher;
    private final HybridOrderExtractor hybridExtractor;
    private final MultiTurnOrderMerger multiTurnMerger;

    @Override
    @Transactional(readOnly = true)
    public ExtractResponse extractSingle(ExtractRequest request) {
        CatalogLexiconMatcher.Snapshot snapshot = catalogMatcher.loadSnapshot();
        HybridOrderExtractor.TurnAnalysis analysis = hybridExtractor.analyzeMessage(
                request.getText(),
                request.isUseLlm(),
                request.getLlm(),
                snapshot,
                "t1",
                null
        );

        List<ExtractionWarningResponse> warnings = new ArrayList<>();
        List<LineOrderItemResponse> lineItems = new ArrayList<>();
        int totalKnown = 0;
        boolean hasPriced = false;
        boolean anyOutOfStock = false;

        List<HybridOrderExtractor.VariantSlice> slices = analysis.variantSlices();
        if (analysis.matchedItemStatus() != com.example.voie.entity.enums.FieldStatus.MISSING || !slices.isEmpty()) {
            if (slices.isEmpty()) {
                LineOrderItemResponse single = hybridExtractor.buildLinkedLineItem(
                        1, "t1", analysis.matchedItemSku(), analysis.matchedItemCategoryCode(),
                        analysis.matchedItemText(), analysis.matchedItemNormalized(), analysis.matchedItemStatus(),
                        null, null, com.example.voie.entity.enums.FieldStatus.MISSING,
                        null, null, com.example.voie.entity.enums.FieldStatus.MISSING,
                        null, com.example.voie.entity.enums.FieldStatus.MISSING,
                        snapshot, warnings
                );
                lineItems.add(single);
                if (Boolean.TRUE.equals(single.getOutOfStock())) anyOutOfStock = true;
                if (single.getLineTotalVnd() != null) {
                    totalKnown += single.getLineTotalVnd();
                    hasPriced = true;
                }
            } else {
                for (int i = 0; i < slices.size(); i++) {
                    HybridOrderExtractor.VariantSlice slice = slices.get(i);
                    LineOrderItemResponse built = hybridExtractor.buildLinkedLineItem(
                            i + 1, "t1", analysis.matchedItemSku(), analysis.matchedItemCategoryCode(),
                            analysis.matchedItemText(), analysis.matchedItemNormalized(), analysis.matchedItemStatus(),
                            slice.colorCode(), slice.colorDisplay(), slice.colorStatus(),
                            slice.sizeCode(), slice.sizeDisplay(), slice.sizeStatus(),
                            slice.qty(), slice.qtyStatus(),
                            snapshot, warnings
                    );
                    lineItems.add(built);
                    if (Boolean.TRUE.equals(built.getOutOfStock())) anyOutOfStock = true;
                    if (built.getLineTotalVnd() != null) {
                        totalKnown += built.getLineTotalVnd();
                        hasPriced = true;
                    }
                }
            }
        }

        String orderStatus = hybridExtractor.computeOverallOrderStatus(
                analysis.fields(), lineItems, analysis.cancelIntentDetected(), analysis.returnIntentDetected());
        warnings = hybridExtractor.buildStandardWarnings(
                analysis.fields(),
                analysis.cancelIntentDetected(),
                analysis.returnIntentDetected(),
                analysis.exchangeIntentDetected(),
                warnings);

        return ExtractResponse.builder()
                .inputText(analysis.targetText())
                .originalText(analysis.originalText())
                .spanSourceMode(analysis.spanSourceMode())
                .llmPreprocess(analysis.llmPreprocess())
                .method(ExtractionMethod.M3_hybrid_ner_norm)
                .orderStatus(orderStatus)
                .cancelIntentDetected(analysis.cancelIntentDetected())
                .cancelEvidenceSpan(analysis.cancelEvidenceSpan())
                .returnIntentDetected(analysis.returnIntentDetected())
                .returnEvidenceSpan(analysis.returnEvidenceSpan())
                .exchangeIntentDetected(analysis.exchangeIntentDetected())
                .exchangeEvidenceSpan(analysis.exchangeEvidenceSpan())
                .estimatedTotalVnd(hasPriced ? totalKnown : null)
                .outOfStock(anyOutOfStock)
                .spans(analysis.resolvedSpans())
                .fields(analysis.fields())
                .lineItems(lineItems)
                .warnings(warnings)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public MultiTurnExtractResponse extractTurns(ExtractTurnsRequest request) {
        CatalogLexiconMatcher.Snapshot snapshot = catalogMatcher.loadSnapshot();
        return multiTurnMerger.mergeConversation(request, snapshot);
    }
}
