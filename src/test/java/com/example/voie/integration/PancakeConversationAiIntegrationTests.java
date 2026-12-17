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

        // Conversation automatically links order & transitions to CONVERTED_TO_ORDER (PENDING_REVIEW)
        performGet("/api/v1/conversations-inbox/" + conversationId, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONVERTED_TO_ORDER"))
                .andExpect(jsonPath("$.data.linked_draft_order_id").value(orderId))
                .andExpect(jsonPath("$.data.linked_draft_order_status").value("PENDING_REVIEW"));

        // Active queue hides converted threads waiting for order review
        performGet("/api/v1/conversations-inbox?activeOnly=true&keyword=Minh", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(0));

        // 7. HITL Confirm -> CONFIRMED moves conversation to CLOSED (out of active queue, into archive)
        performPatch("/api/v1/orders/" + orderId + "/review", Map.of(
                "status", "CONFIRMED",
                "note", "Đã gọi xác nhận"
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.order_note", containsString("Đã gọi xác nhận")));

        performGet("/api/v1/conversations-inbox/" + conversationId, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"))
                .andExpect(jsonPath("$.data.linked_draft_order_status").value("CONFIRMED"));

        performGet("/api/v1/conversations-inbox?activeOnly=true&keyword=Minh", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(0));

        performGet("/api/v1/conversations-inbox?status=CLOSED&keyword=Minh", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(1));

        performGet("/api/v1/customers?keyword=0912345678", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(1));

        // 8. Cancel confirmed order -> CANCELLED reopens conversation to IN_PROGRESS in active queue
        performPatch("/api/v1/orders/" + orderId + "/review", Map.of(
                "status", "CANCELLED",
                "note", "Khách báo đổi ý"
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancel_reason").value("Khách báo đổi ý"));

        performGet("/api/v1/conversations-inbox/" + conversationId, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.linked_draft_order_status").value("CANCELLED"));

        performGet("/api/v1/conversations-inbox?activeOnly=true&keyword=Minh", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(1));

        // 9. Second DraftOrder rejected -> REJECTED closes linked conversation & removes from active queue
        MvcResult rejectedOrderRes = performPost("/api/v1/orders", Map.of(
                "raw_message", "Đơn test bị từ chối",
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
                        "quantity", 1,
                        "unit_price_vnd", 249000
                ))
        ), adminToken)
                .andExpect(status().isCreated())
                .andReturn();
        String rejectedOrderId = objectMapper.readTree(rejectedOrderRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        performPatch("/api/v1/orders/" + rejectedOrderId + "/review", Map.of(
                "status", "REJECTED",
                "note", "Đơn trùng / không hợp lệ"
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        performGet("/api/v1/conversations-inbox/" + conversationId, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"))
                .andExpect(jsonPath("$.data.linked_draft_order_status").value("REJECTED"));

        performGet("/api/v1/conversations-inbox?activeOnly=true&keyword=Minh", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(0));

        // 10. Customer replying to a CLOSED conversation reopens it to OPEN in active queue
        performPost("/api/v1/conversations-inbox/" + conversationId + "/messages", Map.of(
                "sender_type", "CUSTOMER",
                "message_text", "Shop ơi cho mình đặt lại mẫu khác nhé"
        ), adminToken)
                .andExpect(status().isCreated());

        performGet("/api/v1/conversations-inbox?activeOnly=true&keyword=Minh", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(1));
    }

    @Test
    @DisplayName("Pancake AI Assist returns OUT_OF_STOCK_NOTICE reply for missing variant combo and unlisted color")
    void aiAssistRepliesOutOfStockNoticeForUnavailableVariants() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        // 1. Missing combo (Trắng size XL does not exist on AT-01)
        MvcResult conv1Res = performPost("/api/v1/conversations-inbox", Map.of(
                "channel", "PANCAKE",
                "customer_name", "Khách Hết Size",
                "initial_message", "Cho mình 1 áo thun cổ tròn màu trắng size XL"
        ), adminToken)
                .andExpect(status().isCreated())
                .andReturn();
        String conv1Id = objectMapper.readTree(conv1Res.getResponse().getContentAsString())
                .path("data").path("id").asText();

        performPost("/api/v1/conversations-inbox/" + conv1Id + "/ai-assist", Map.of("use_llm", false), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.m3_extraction.out_of_stock").value(true))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].unit_price_vnd").value(159000))
                .andExpect(jsonPath("$.data.llm_assist.reply_mode").value("OUT_OF_STOCK_NOTICE"))
                .andExpect(jsonPath("$.data.llm_assist.suggested_reply", containsString("Trắng")));

        // 2. Unlisted color ("màu đỏ") on AT-01
        MvcResult conv2Res = performPost("/api/v1/conversations-inbox", Map.of(
                "channel", "PANCAKE",
                "customer_name", "Khách Màu Đỏ",
                "initial_message", "Lấy 1 áo thun cổ tròn màu đỏ size M"
        ), adminToken)
                .andExpect(status().isCreated())
                .andReturn();
        String conv2Id = objectMapper.readTree(conv2Res.getResponse().getContentAsString())
                .path("data").path("id").asText();

        performPost("/api/v1/conversations-inbox/" + conv2Id + "/ai-assist", Map.of("use_llm", false), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.m3_extraction.out_of_stock").value(true))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].unit_price_vnd").value(159000))
                .andExpect(jsonPath("$.data.llm_assist.reply_mode").value("OUT_OF_STOCK_NOTICE"))
                .andExpect(jsonPath("$.data.llm_assist.suggested_reply", containsString("đỏ")));

        // Verify public storefront /shop can read active SKU variants without staff token
        performGet("/api/v1/catalog/variants/AT-01")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
