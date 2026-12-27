package com.example.voie.service;

import com.example.voie.entity.dto.request.BenchmarkEvaluateRequest;
import com.example.voie.entity.dto.response.BenchmarkLiveEvalResponse;

import java.util.Map;

public interface ReferenceDataService {

    Map<String, Object> getQuickSamples();

    Map<String, Object> getConversations();

    Map<String, Object> getBenchmarks();

    BenchmarkLiveEvalResponse evaluateLiveM3(BenchmarkEvaluateRequest request);
}
