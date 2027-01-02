package com.example.voie.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReferenceDataIntegrationTests extends BaseIntegrationTest {

        @Test
        @DisplayName("Reference endpoints serve curated samples and conversations")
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
        }
}
