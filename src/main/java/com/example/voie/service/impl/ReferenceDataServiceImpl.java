package com.example.voie.service.impl;

import com.example.voie.service.ReferenceDataService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class ReferenceDataServiceImpl implements ReferenceDataService {

    @Override
    public Map<String, Object> getQuickSamples() {
        // TODO: Triển khai đọc bộ mẫu quick samples
        return Map.of("samples", List.of());
    }

    @Override
    public Map<String, Object> getConversations() {
        // TODO: Triển khai đọc bộ mẫu hội thoại đa lượt
        return Map.of("conversations", List.of());
    }

    @Override
    public Map<String, Object> getBenchmarks() {
        // TODO: Triển khai đọc kết quả benchmark thực nghiệm
        return Map.of("results", Map.of());
    }
}
