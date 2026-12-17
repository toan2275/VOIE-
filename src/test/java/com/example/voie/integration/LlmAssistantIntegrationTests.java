package com.example.voie.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class LlmAssistantIntegrationTests extends BaseIntegrationTest {

    @Test
    @DisplayName("GET /api/v1/llm/status is public and reports offline_fallback available")
    void llmStatusReflectsConfiguration() throws Exception {
        performGet("/api/v1/llm/status")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.offline_fallback_available").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/llm/normalize falls back cleanly when requested Gemini without API key and returns Offset Map")
    void normalizeFallsBackSafelyWithoutApiKey() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        Map<String, Object> body = Map.of(
                "text", "cho e aophong2c den szL sdt 0912.345.678",
                "use_llm", true,
                "llm", Map.of("provider", "gemini")
        );

        performPost("/api/v1/llm/normalize", body, staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider_used").value("offline_fallback"))
                .andExpect(jsonPath("$.data.changed").value(true))
                .andExpect(jsonPath("$.data.normalized_text", containsString("size L")))
                .andExpect(jsonPath("$.data.offset_map.length()").value(greaterThan(2)));
    }

    @Test
    @DisplayName("POST /api/v1/llm/suggest-question generates both missing-field CSKH question and ALL_FOUND confirmation with VND total")
    void suggestQuestionHandlesMissingAndAllFound() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        performPost("/api/v1/llm/suggest-question", Map.of(
                "field", "ATTR_COLOR",
                "status", "AMBIGUOUS",
                "raw_value", "xanh"
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mode").value("FOLLOW_UP"))
                .andExpect(jsonPath("$.data.question", containsString("xanh")));

        performPost("/api/v1/llm/suggest-question", Map.of(
                "field", "ALL",
                "status", "ALL_FOUND",
                "customer_name", "Lan",
                "phone", "0912345678",
                "shipping_address", "12 Nguyễn Trãi, Hà Nội",
                "items", List.of(Map.of(
                        "sku", "AT-01",
                        "raw_product_text", "Áo thun cổ tròn",
                        "color", "Đen",
                        "size", "L",
                        "quantity", 2,
                        "unit_price_vnd", 159000
                ))
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mode").value("CONFIRM_ORDER"))
                .andExpect(jsonPath("$.data.estimated_total_vnd").value(318000))
                .andExpect(jsonPath("$.data.question", containsString("318.000")))
                .andExpect(jsonPath("$.data.question", containsString("0912345678")));
    }

    @Test
    @DisplayName("POST /api/v1/llm/assist-conversation respects strict boundary can_auto_create_order=false and gives Catalog advice")
    void assistConversationEnforcesBoundaryAndCatalogAdvice() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        Map<String, Object> req = Map.of(
                "customer_name", "Nguyễn Văn A",
                "use_llm", false,
                "turns", List.of(
                        Map.of("id", "t1", "sender", "CUSTOMER", "text", "Shop có áo polo màu đen size L không?")
                )
        );

        performPost("/api/v1/llm/assist-conversation", req, staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.can_auto_create_order").value(false))
                .andExpect(jsonPath("$.data.product_advice.length()").value(greaterThan(0)))
                .andExpect(jsonPath("$.data.suggested_reply", containsString("26")))
                .andExpect(jsonPath("$.data.suggested_reply", containsString("219.000")));
    }

    @Test
    @DisplayName("Cách 1: Answers latest customer question directly (size advice + post material/shipping facts + side question on READY order)")
    void assistConversationAnswersSpecificQuestionsDirectly() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        // 1. Height/weight size recommendation + material & shipping extracted from linked SalePost content
        Map<String, Object> reqQa = Map.of(
                "customer_name", "Thu Hà",
                "use_llm", false,
                "post_title", "Áo thun cổ tròn basic AT-01",
                "post_content", "Chất vải Cotton 100% co giãn 4 chiều thoáng mát. Freeship toàn quốc khi mua từ 2 áo.",
                "post_price_vnd", 159000,
                "turns", List.of(
                        Map.of("id", "t1", "sender", "CUSTOMER", "text", "Lấy 1 áo thun cổ tròn màu đen"),
                        Map.of("id", "t2", "sender", "CUSTOMER", "text", "Mình 1m72 65kg mặc size gì, chất liệu vải gì với có freeship không vậy shop?")
                )
        );

        performPost("/api/v1/llm/assist-conversation", reqQa, staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.understood_intent").value("PRODUCT_INQUIRY"))
                .andExpect(jsonPath("$.data.reply_mode").value("PRODUCT_ADVICE"))
                .andExpect(jsonPath("$.data.suggested_reply", containsString("size L")))
                .andExpect(jsonPath("$.data.suggested_reply", containsString("Cotton 100%")))
                .andExpect(jsonPath("$.data.suggested_reply", containsString("Freeship")));

        // 2. Customer already provided all order slots, then asks a shipping question -> answer shipping first + confirm total
        Map<String, Object> reqReadyWithSideQuestion = Map.of(
                "customer_name", "Minh Quân",
                "use_llm", false,
                "post_title", "Áo thun cổ tròn basic AT-01",
                "post_content", "Freeship toàn quốc từ 2 áo, giao nhanh 2-3 ngày.",
                "post_price_vnd", 159000,
                "turns", List.of(
                        Map.of("id", "t1", "sender", "CUSTOMER", "text", "Cho mình 2 áo thun cổ tròn màu đen size L giao 12 Nguyễn Trãi Hà Nội sđt 0912345678"),
                        Map.of("id", "t2", "sender", "CUSTOMER", "text", "Phí ship thế nào shop ơi?")
                )
        );

        performPost("/api/v1/llm/assist-conversation", reqReadyWithSideQuestion, staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.suggested_reply", containsString("Freeship toàn quốc từ 2 áo")))
                .andExpect(jsonPath("$.data.suggested_reply", containsString("318.000")));
    }
}
