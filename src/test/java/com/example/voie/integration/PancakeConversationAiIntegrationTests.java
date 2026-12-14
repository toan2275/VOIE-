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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class PancakeConversationAiIntegrationTests extends BaseIntegrationTest {

    @Test
    @DisplayName("End-to-end Pancake AI flow with clean DB: create conversation, search, append message + unread_count, run ai-assist, create linked DraftOrder & review")
    void endToEndPancakeAiConversationToConfirmedOrder() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        // 1. Clean DB starts with zero demo conversations; create a real conversation session
        MvcResult createConvRes = performPost("/api/v1/conversations-inbox", Map.of(
                "channel", "PANCAKE",
                "customer_name", "Hoàng Minh Anh",
                "initial_message", "Shop có áo polo màu đen size L không?"
        ), adminToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.unread_count").value(1))
                .andReturn();

        JsonNode convJson = objectMapper.readTree(createConvRes.getResponse().getContentAsString());
        String conversationId = convJson.path("data").path("id").asText();

        // 2. Search conversations list by keyword finds the newly created session
        performGet("/api/v1/conversations-inbox?keyword=Minh", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(greaterThanOrEqualTo(1)));

        // 3. Mark as read resets unread_count to 0
        performPatch("/api/v1/conversations-inbox/" + conversationId + "/read", Map.of(), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unread_count").value(0));

        // 4. Append customer follow-up message -> unread_count becomes 1
        performPost("/api/v1/conversations-inbox/" + conversationId + "/messages", Map.of(
                "sender_type", "CUSTOMER",
                "message_text", "Cho mình lấy 2 chiếc giao 12 Nguyễn Trãi Hà Nội sđt 0912345678"
        ), adminToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sender_type").value("CUSTOMER"));

        // 5. Run unified AI assist (LLM + M3)
        performPost("/api/v1/conversations-inbox/" + conversationId + "/ai-assist", Map.of(
                "use_llm", false
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.llm_assist.can_auto_create_order").value(false))
                .andExpect(jsonPath("$.data.llm_assist.suggested_reply").isNotEmpty())
                .andExpect(jsonPath("$.data.m3_extraction.fields.QTY.normalized_value").value(2))
                .andExpect(jsonPath("$.data.m3_extraction.fields.PHONE.normalized_value").value("0912345678"));

        // 6. Operator saves DraftOrder linked to source_conversation_id
        MvcResult orderRes = performPost("/api/v1/orders", Map.of(
                "raw_message", "Shop có áo polo màu đen size L không?\nCho mình lấy 2 chiếc giao 12 Nguyễn Trãi Hà Nội sđt 0912345678",
                "customer_name", "Hoàng Minh Anh",
                "phone", "0912345678",
                "shipping_address", "12 Nguyễn Trãi Hà Nội",
                "source_conversation_id", conversationId,
                "extraction_engine", "M3_hybrid_ner_norm",
                "items", List.of(Map.of(
                        "sku", "PL-01",
                        "raw_product_text", "áo polo",
                        "color", "Đen",
                        "size", "L",
                        "quantity", 2,
                        "unit_price_vnd", 249000
                ))
        ), adminToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.total_amount_vnd").value(498000))
                .andReturn();

        JsonNode orderJson = objectMapper.readTree(orderRes.getResponse().getContentAsString());
        String orderId = orderJson.path("data").path("id").asText();

        // Conversation automatically links order & transitions to CONVERTED_TO_ORDER
        performGet("/api/v1/conversations-inbox/" + conversationId, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONVERTED_TO_ORDER"))
                .andExpect(jsonPath("$.data.linked_draft_order_id").value(orderId));

        // 7. HITL Confirm -> CONFIRMED (auto-creates real CRM customer), then Cancel -> CANCELLED with reason
        performPatch("/api/v1/orders/" + orderId + "/review", Map.of(
                "status", "CONFIRMED",
                "note", "Đã gọi xác nhận"
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.order_note", containsString("Đã gọi xác nhận")));

        performGet("/api/v1/customers?keyword=0912345678", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(1));

        performPatch("/api/v1/orders/" + orderId + "/review", Map.of(
                "status", "CANCELLED",
                "note", "Khách báo đổi ý"
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancel_reason").value("Khách báo đổi ý"));
    }
}
