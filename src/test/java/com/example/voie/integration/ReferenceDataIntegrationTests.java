package com.example.voie.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReferenceDataIntegrationTests extends BaseIntegrationTest {

        @Test
        @DisplayName("Reference endpoints serve curated samples, conversations and M1/M2/M3 benchmarks")
        void referenceEndpointsServeCuratedArtifacts() throws Exception {
                performGet("/api/v1/samples")
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.samples").isArray())
                                .andExpect(jsonPath("$.data.samples.length()").value(16))
                                .andExpect(jsonPath("$.data.samples[0].text").isNotEmpty());

                performGet("/api/v1/conversations")
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.conversations").isArray())
                                .andExpect(jsonPath("$.data.conversations.length()").value(18))
                                .andExpect(jsonPath("$.data.conversations[0].id").value("CONV-01"));

                performGet("/api/v1/benchmarks")
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.experiment_suite")
                                                .value("VOIE_Step3_Extraction_Comparison"))
                                .andExpect(jsonPath("$.data.train_records").value(380))
                                .andExpect(jsonPath("$.data.results.M1_baseline_regex.test_independent.span_micro.f1")
                                                .value(0.8457))
                                .andExpect(jsonPath("$.data.results.M2_ner_perceptron.test_independent.span_micro.f1")
                                                .value(0.8939))
                                .andExpect(jsonPath("$.data.results.M3_hybrid_ner_norm.test_independent.span_micro.f1")
                                                .value(0.9286))
                                .andExpect(jsonPath(
                                                "$.data.results.M3_hybrid_ner_norm.test_independent.by_slice.abbreviation.span_micro_f1")
                                                .value(1));
        }

        @Test
        @DisplayName("Live M3 evaluation requires JWT auth and computes real extraction accuracy metrics")
        void liveEvaluationRequiresAuthAndRunsM3Engine() throws Exception {
                performPost("/api/v1/benchmarks/evaluate", Map.of("phenomenon", "abbreviation", "use_llm", false), null)
                                .andExpect(status().isUnauthorized());

                String staffToken = loginAndGetAccessToken("staff", "Staff@123");

                performPost("/api/v1/benchmarks/evaluate", Map.of(
                                "phenomenon", "abbreviation",
                                "use_llm", false), staffToken)
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.engine").value("M3_hybrid_ner_norm"))
                                .andExpect(jsonPath("$.data.phenomenon_filter").value("abbreviation"))
                                .andExpect(jsonPath("$.data.total_samples").value(4))
                                .andExpect(jsonPath("$.data.results.length()").value(4))
                                .andExpect(jsonPath("$.data.results[0].comparisons.length()").value(9));

                performPost("/api/v1/benchmarks/evaluate", Map.of(
                                "custom_text", "Cho mình 2 áo polo đen size L tới 15 Lê Lợi Q1 sđt 0912345678",
                                "use_llm", false), staffToken)
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.phenomenon_filter").value("custom"))
                                .andExpect(jsonPath("$.data.total_samples").value(1))
                                .andExpect(jsonPath("$.data.results[0].extraction.method").value("M3_hybrid_ner_norm"));
        }
}
