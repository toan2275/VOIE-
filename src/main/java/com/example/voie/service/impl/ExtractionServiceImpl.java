package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.ExtractRequest;
import com.example.voie.entity.dto.request.ExtractTurnsRequest;
import com.example.voie.entity.dto.response.ExtractResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;
import com.example.voie.entity.enums.ExtractionMethod;
import com.example.voie.service.ExtractionService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class ExtractionServiceImpl implements ExtractionService {

    @Override
    public ExtractResponse extractSingle(ExtractRequest request) {
        // TODO: Triển khai trích xuất Hybrid M3 (NER + Rule + Catalog) cho 1 tin nhắn
        return ExtractResponse.builder()
                .inputText(request.getText())
                .originalText(request.getText())
                .method(ExtractionMethod.M3_hybrid_ner_norm)
                .orderStatus("SKELETON")
                .spans(List.of())
                .fields(Map.of())
                .warnings(List.of())
                .build();
    }

    @Override
    public MultiTurnExtractResponse extractTurns(ExtractTurnsRequest request) {
        // TODO: Triển khai trích xuất & gộp hội thoại đa lượt Pancake bằng engine M3
        return MultiTurnExtractResponse.builder()
                .method(ExtractionMethod.M3_hybrid_ner_norm)
                .orderStatus("SKELETON")
                .turns(List.of())
                .fields(Map.of())
                .lineItems(List.of())
                .overrideHistory(List.of())
                .conflictWarnings(List.of())
                .warnings(List.of())
                .build();
    }
}
