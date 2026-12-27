package com.example.voie.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class HitlFeedbackIntegrationTests extends BaseIntegrationTest {

    @Test
    @DisplayName("Module HITL Feedback: records manual & auto order-edit corrections, exports JSONL dataset, and updates summary")
    void hitlFeedbackCrudAutoCaptureOnOrderEditAndExportJsonl() throws Exception {
        performGet("/api/v1/hitl-feedback")
                .andExpect(status().isUnauthorized());

        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        // Create a draft order with incomplete/incorrect fields
        MvcResult orderRes = performPost("/api/v1/orders", Map.of(
                "raw_message", "Cho minh 1 ao thun trang size M",
                "customer_name", "Nguyen Van Test",
                "items", List.of(Map.of(
                        "sku", "AT-01",
                        "raw_product_text", "áo thun",
                        "color", "TRANG",
                        "size", "M",
                        "quantity", 1,
                        "unit_price_vnd", 159000
                ))
        ), staffToken).andExpect(status().isCreated()).andReturn();
        String orderId = objectMapper.readTree(orderRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Editing the order triggers automatic HITL feedback capture for PHONE, ADDR, ATTR_SIZE, QTY
        performPut("/api/v1/orders/" + orderId, Map.of(
                "raw_message", "Cho minh 1 ao thun trang size M",
                "customer_name", "Nguyen Van Test",
                "phone", "0912345678",
                "shipping_address", "12 Nguyễn Trãi, Thanh Xuân, Hà Nội",
                "items", List.of(Map.of(
                        "sku", "AT-01",
                        "raw_product_text", "áo thun",
                        "color", "TRANG",
                        "size", "L",
                        "quantity", 2,
                        "unit_price_vnd", 159000
                ))
        ), staffToken).andExpect(status().isOk());

        // Manual HITL feedback creation
        MvcResult createFbRes = performPost("/api/v1/hitl-feedback", Map.of(
                "draft_order_id", orderId,
                "raw_text", "Ship cho chị 2 áo polo đên xl sđt 0987654321",
                "engine_used", "M3_hybrid_ner_norm",
                "predicted_json", "{\"ATTR_COLOR\":\"AMBIGUOUS\"}",
                "corrected_json", "{\"ATTR_COLOR\":\"DEN\"}",
                "corrected_fields", "ATTR_COLOR"
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNotEmpty())
                .andExpect(jsonPath("$.data.exported_to_dataset").value(false))
                .andReturn();
        String manualFbId = objectMapper.readTree(createFbRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Verify list & summary reflect both auto-captured and manual samples
        performGet("/api/v1/hitl-feedback?exportedOnly=false&page=0&size=20", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.content[*].corrected_fields", hasItem(containsString("PHONE"))));

        performGet("/api/v1/hitl-feedback/summary", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_count", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.pending_export_count", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.field_error_breakdown.PHONE", greaterThanOrEqualTo(1)));

        // Reports operational summary also reflects the captured field errors
        performGet("/api/v1/reports/summary?days=30", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.field_error_breakdown.PHONE", greaterThanOrEqualTo(1)));

        // Export JSONL dataset & verify items marked exported
        MvcResult exportRes = performPost("/api/v1/hitl-feedback/export", Map.of(
                "include_already_exported", false,
                "mark_exported", true
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.exported_count", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.jsonl_content", containsString("0987654321")))
                .andReturn();
        JsonNode exportData = objectMapper.readTree(exportRes.getResponse().getContentAsString()).path("data");
        org.junit.jupiter.api.Assertions.assertTrue(exportData.path("filename").asText().endsWith(".jsonl"));

        performGet("/api/v1/hitl-feedback/summary", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pending_export_count").value(0));

        // Delete manual sample cleanly
        mockMvc.perform(delete("/api/v1/hitl-feedback/" + manualFbId)
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk());
    }
}
