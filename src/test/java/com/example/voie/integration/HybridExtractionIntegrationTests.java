package com.example.voie.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class HybridExtractionIntegrationTests extends BaseIntegrationTest {

    @Test
    @DisplayName("M3 Single: Extracts teencode concatenated shirt, color, size, dotted phone, and address")
    void extractSingleHandlesTeencodeAndCatalog() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        Map<String, Object> body = Map.of(
                "text", "cho e ao thun co tron 2c den szL dc 12 nguyen trai hn sdt 0912.345.678",
                "method", "M3_hybrid_ner_norm",
                "use_llm", false
        );

        performPost("/api/v1/extract", body, staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.method").value("M3_hybrid_ner_norm"))
                .andExpect(jsonPath("$.data.span_source_mode").value("ORIGINAL"))
                .andExpect(jsonPath("$.data.fields.ITEM.status").value("FOUND"))
                .andExpect(jsonPath("$.data.fields.ATTR_COLOR.status").value("FOUND"))
                .andExpect(jsonPath("$.data.fields.ATTR_SIZE.status").value("FOUND"))
                .andExpect(jsonPath("$.data.fields.QTY.normalized_value").value(2))
                .andExpect(jsonPath("$.data.fields.PHONE.status").value("FOUND"))
                .andExpect(jsonPath("$.data.fields.PHONE.normalized_value").value("0912345678"))
                .andExpect(jsonPath("$.data.fields.ADDR.status").value("FOUND"));

        performPost("/api/v1/extract", Map.of(
                "text", "cho e aophong2c den szL dc 12 nguyen trai hn sdt 0912.345.678",
                "method", "M3_hybrid_ner_norm",
                "use_llm", false
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fields.ITEM.status").value("AMBIGUOUS"))
                .andExpect(jsonPath("$.data.fields.QTY.normalized_value").value(2))
                .andExpect(jsonPath("$.data.fields.PHONE.normalized_value").value("0912345678"));
    }

    @Test
    @DisplayName("M3 Single: Zero Hallucination keeps ambiguous colors/sizes and out-of-catalog items clean")
    void extractSingleEnforcesZeroHallucinationGuards() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        performPost("/api/v1/extract", Map.of(
                "text", "lay cho anh quan jean mau xanh size vua",
                "method", "M3_hybrid_ner_norm",
                "use_llm", false
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fields.ITEM.status").value("OUT_OF_CATALOG"))
                .andExpect(jsonPath("$.data.fields.ATTR_COLOR.status").value("AMBIGUOUS"))
                .andExpect(jsonPath("$.data.fields.ATTR_SIZE.status").value("AMBIGUOUS"))
                .andExpect(jsonPath("$.data.fields.QTY.status").value("MISSING"));
    }

    @Test
    @DisplayName("M3 Multi-turn: Ignores STAFF noise, tracks customer overrides, splits multiple lines, and flags CANCEL_INTENT")
    void extractTurnsHandlesStaffContextOverridesAndCancelIntent() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        Map<String, Object> overrideReq = Map.of(
                "method", "M3_hybrid_ner_norm",
                "use_llm", false,
                "turns", List.of(
                        Map.of("id", "t1", "sender", "CUSTOMER", "text", "Lấy 1 áo hoodie màu đen size L giao 82 Trần Hưng Đạo Q5"),
                        Map.of("id", "t2", "sender", "STAFF", "text", "Dạ shop có sẵn 20 mẫu áo, bạn đợi mình xác nhận ạ"),
                        Map.of("id", "t3", "sender", "CUSTOMER", "text", "À thôi đổi sang màu xám size XL nhé, sđt 0909123456")
                )
        );

        performPost("/api/v1/extract-turns", overrideReq, staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fields.ATTR_COLOR.value").value("Xám"))
                .andExpect(jsonPath("$.data.fields.ATTR_SIZE.value").value("XL"))
                .andExpect(jsonPath("$.data.fields.PHONE.normalized_value").value("0909123456"))
                .andExpect(jsonPath("$.data.override_history.length()").value(greaterThan(0)))
                .andExpect(jsonPath("$.data.line_items.length()").value(greaterThan(0)));

        Map<String, Object> multiLineCancelReq = Map.of(
                "method", "M3_hybrid_ner_norm",
                "use_llm", false,
                "turns", List.of(
                        Map.of("id", "m1", "sender", "CUSTOMER", "text", "Cho mình 1 áo thun trắng size M và 1 áo polo đen size L"),
                        Map.of("id", "m2", "sender", "CUSTOMER", "text", "Thôi hủy đơn nhé, mình không đặt nữa")
                )
        );

        performPost("/api/v1/extract-turns", multiLineCancelReq, staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancel_intent_detected").value(true))
                .andExpect(jsonPath("$.data.line_items.length()").value(2));

        // Partial item (SKU + color without size yet) still auto-fills suggested unit price
        performPost("/api/v1/extract", Map.of(
                "text", "Cho mình 2 áo thun cổ tròn màu đen",
                "method", "M3_hybrid_ner_norm",
                "use_llm", false
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.line_items[0].sku").value("AT-01"))
                .andExpect(jsonPath("$.data.line_items[0].unit_price_vnd").value(159000));
    }
}
