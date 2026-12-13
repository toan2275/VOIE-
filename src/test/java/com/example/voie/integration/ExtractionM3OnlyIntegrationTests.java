package com.example.voie.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExtractionM3OnlyIntegrationTests extends BaseIntegrationTest {

    @Test
    @DisplayName("Extraction endpoints accept M3_hybrid_ner_norm only and reject M1/M2")
    void extractAcceptsOnlyM3AndRejectsM1M2() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        performPost("/api/v1/extract", Map.of(
                "text", "Cho 1 áo thun trắng size M",
                "use_llm", false
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.method").value("M3_hybrid_ner_norm"));

        performPost("/api/v1/extract-turns", Map.of(
                "turns", List.of(Map.of("id", "t1", "text", "Lấy 1 áo polo đen L")),
                "use_llm", false
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.method").value("M3_hybrid_ner_norm"));

        performPost("/api/v1/extract", Map.of(
                "text", "Cho 1 áo thun trắng size M",
                "method", "M1_baseline_regex",
                "use_llm", false
        ), staffToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("COM_003"));

        performPost("/api/v1/extract", Map.of(
                "text", "Cho 1 áo thun trắng size M",
                "method", "M2_ner_perceptron",
                "use_llm", false
        ), staffToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("COM_003"));
    }

    @Test
    @DisplayName("Compare endpoint is removed while benchmarks and health report M3")
    void compareRemovedAndBenchmarksRetainedForM3() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        performPost("/api/v1/compare", Map.of("text", "test", "use_llm", false), staffToken)
                .andExpect(status().isNotFound());

        performGet("/api/v1/benchmarks")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        performGet("/api/v1/health")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.default_method").value("M3_hybrid_ner_norm"));
    }
}
