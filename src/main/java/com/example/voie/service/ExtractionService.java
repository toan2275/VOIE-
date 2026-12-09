package com.example.voie.service;

import com.example.voie.entity.dto.request.CompareRequest;
import com.example.voie.entity.dto.request.ExtractRequest;
import com.example.voie.entity.dto.request.ExtractTurnsRequest;
import com.example.voie.entity.dto.response.CompareResponse;
import com.example.voie.entity.dto.response.ExtractResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;

public interface ExtractionService {

    ExtractResponse extractSingle(ExtractRequest request);

    MultiTurnExtractResponse extractTurns(ExtractTurnsRequest request);

    CompareResponse compareModels(CompareRequest request);
}
