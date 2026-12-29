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

        // 8. Cancel confirmed order -> CANCELLED closes linked conversation & removes from active queue until customer replies again
        performPatch("/api/v1/orders/" + orderId + "/review", Map.of(
                "status", "CANCELLED",
                "note", "Khách báo đổi ý"
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancel_reason").value("Khách báo đổi ý"));

        performGet("/api/v1/conversations-inbox/" + conversationId, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"))
                .andExpect(jsonPath("$.data.linked_draft_order_status").value("CANCELLED"));

        performGet("/api/v1/conversations-inbox?activeOnly=true&keyword=Minh", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(0));

        // 8b. Customer sends a new message after CANCELLED -> reopens conversation into round 2, detaches old cancelled order,
        // and M3/ai-assist does NOT include the old cancelled PL-01 items
        performPost("/api/v1/conversations-inbox/" + conversationId + "/messages", Map.of(
                "sender_type", "CUSTOMER",
                "message_text", "Cho mình đặt mới 1 áo sơ mi tay dài công sở màu xanh dương size L giao 12 Nguyễn Trãi Hà Nội sđt 0912345678"
        ), adminToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.order_round").value(2));

        performGet("/api/v1/conversations-inbox/" + conversationId, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.current_order_round").value(2))
                .andExpect(jsonPath("$.data.linked_draft_order_id").doesNotExist());

        performPost("/api/v1/conversations-inbox/" + conversationId + "/ai-assist", Map.of(
                "use_llm", false
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.m3_extraction.line_items.length()").value(1))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].sku").value("SM-01"))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].QTY").value(1))
                .andExpect(jsonPath("$.data.m3_extraction.estimated_total_vnd").value(269000));

        // 9. Second DraftOrder on round 2 rejected -> REJECTED closes linked conversation & removes from active queue
        MvcResult rejectedOrderRes = performPost("/api/v1/orders", Map.of(
                "raw_message", "Cho mình đặt mới 1 áo sơ mi tay dài công sở màu xanh dương size L giao 12 Nguyễn Trãi Hà Nội sđt 0912345678",
                "customer_name", "Hoàng Minh Anh",
                "phone", "0912345678",
                "shipping_address", "12 Nguyễn Trãi Hà Nội",
                "source_conversation_id", conversationId,
                "extraction_engine", "M3_hybrid_ner_norm",
                "items", List.of(Map.of(
                        "sku", "SM-01",
                        "raw_product_text", "áo sơ mi",
                        "color", "Xanh dương",
                        "size", "L",
                        "quantity", 1,
                        "unit_price_vnd", 269000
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

        // 10. Customer replying to a CLOSED conversation reopens it to OPEN in round 3 without leaking old order items
        performPost("/api/v1/conversations-inbox/" + conversationId + "/messages", Map.of(
                "sender_type", "CUSTOMER",
                "message_text", "Shop ơi cho mình đặt lại 1 áo thun cổ tròn màu trắng size M nhé"
        ), adminToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.order_round").value(3));

        performGet("/api/v1/conversations-inbox?activeOnly=true&keyword=Minh", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_elements").value(1));

        performPost("/api/v1/conversations-inbox/" + conversationId + "/ai-assist", Map.of(
                "use_llm", false
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conversation.current_order_round").value(3))
                .andExpect(jsonPath("$.data.m3_extraction.line_items.length()").value(1))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].sku").value("AT-01"))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].QTY").value(1))
                .andExpect(jsonPath("$.data.m3_extraction.estimated_total_vnd").value(159000));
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

    @Test
    @DisplayName("Order round isolation on SalePost Shop Inbox: ordering after CONFIRMED does not recount round 1 items")
    void orderRoundIsolationOnSalePostShopInboxAfterConfirm() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        MvcResult postRes = performPost("/api/v1/posts", Map.of(
                "post_code", "POST-ROUND-ISO",
                "platform", "INTERNAL",
                "product_sku", "AT-01",
                "title", "Áo thun cổ tròn test vòng đơn",
                "content", "Đủ màu Đen, Trắng size M/L giá 159k",
                "price_vnd", 159000,
                "status", "PUBLISHED"
        ), adminToken).andExpect(status().isCreated()).andReturn();
        String postId = objectMapper.readTree(postRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // Round 1: customer orders 2 black L via direct shop inbox
        MvcResult openRes = performPost("/api/v1/posts/" + postId + "/shop-inbox", Map.of(
                "customer_name", "Khách Mua Tiếp",
                "initial_message", "Cho mình 2 cái màu đen size L giao 12 Nguyễn Trãi Hà Nội sđt 0912345678"
        ), null).andExpect(status().isOk()).andReturn();
        JsonNode inboxJson = objectMapper.readTree(openRes.getResponse().getContentAsString()).path("data");
        String convId = inboxJson.path("conversation_id").asText();
        String threadToken = inboxJson.path("thread_token").asText();

        MvcResult order1Res = performPost("/api/v1/orders", Map.of(
                "raw_message", "Cho mình 2 cái màu đen size L giao 12 Nguyễn Trãi Hà Nội sđt 0912345678",
                "customer_name", "Khách Mua Tiếp",
                "phone", "0912345678",
                "shipping_address", "12 Nguyễn Trãi Hà Nội",
                "source_conversation_id", convId,
                "extraction_engine", "M3_hybrid_ner_norm",
                "items", List.of(Map.of(
                        "sku", "AT-01",
                        "raw_product_text", "Áo thun cổ tròn",
                        "color", "Đen",
                        "size", "L",
                        "quantity", 2,
                        "unit_price_vnd", 159000
                ))
        ), adminToken).andExpect(status().isCreated()).andReturn();
        String order1Id = objectMapper.readTree(order1Res.getResponse().getContentAsString()).path("data").path("id").asText();

        // Confirm round 1 order -> closes conversation
        performPatch("/api/v1/orders/" + order1Id + "/review", Map.of("status", "CONFIRMED"), adminToken)
                .andExpect(status().isOk());

        performGet("/api/v1/conversations-inbox/" + convId, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        // Round 2: customer sends another order message -> reopens into round 2 & only extracts round 2 (1 x Trắng M = 159000)
        performPost("/api/v1/posts/" + postId + "/shop-inbox/messages", Map.of(
                "thread_token", threadToken,
                "author_name", "Khách Mua Tiếp",
                "message_text", "Cho thêm 1 cái màu trắng size M nữa shop"
        ), null).andExpect(status().isCreated());

        performPost("/api/v1/conversations-inbox/" + convId + "/ai-assist", Map.of("use_llm", false), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conversation.status").value("OPEN"))
                .andExpect(jsonPath("$.data.conversation.current_order_round").value(2))
                .andExpect(jsonPath("$.data.conversation.linked_draft_order_id").doesNotExist())
                .andExpect(jsonPath("$.data.m3_extraction.line_items.length()").value(1))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].sku").value("AT-01"))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].ATTR_COLOR").value("Trắng"))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].ATTR_SIZE").value("M"))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].QTY").value(1))
                .andExpect(jsonPath("$.data.m3_extraction.estimated_total_vnd").value(159000));
    }

    @Test
    @DisplayName("AI handles post-order RETURN_INTENT and EXCHANGE_INTENT to different model with inventory restoration")
    void postOrderReturnAndExchangeToDifferentModelFlow() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        // 1. Create initial conversation and confirm 1 AK-01-BLACK-L (stock drops 19 -> 18)
        MvcResult convRes = performPost("/api/v1/conversations-inbox", Map.of(
                "channel", "PANCAKE",
                "customer_name", "Phạm Gia Huy",
                "initial_message", "Đặt 1 áo khoác dù gió 2 lớp màu đen size L giao 88 Lê Lợi Hà Nội 0987111222"
        ), adminToken).andExpect(status().isCreated()).andReturn();
        String convId = objectMapper.readTree(convRes.getResponse().getContentAsString()).path("data").path("id").asText();

        MvcResult order1Res = performPost("/api/v1/orders", Map.of(
                "raw_message", "Đặt 1 áo khoác dù gió 2 lớp màu đen size L giao 88 Lê Lợi Hà Nội 0987111222",
                "customer_name", "Phạm Gia Huy",
                "phone", "0987111222",
                "shipping_address", "88 Lê Lợi Hà Nội",
                "source_conversation_id", convId,
                "items", List.of(Map.of(
                        "sku", "AK-01",
                        "raw_product_text", "Áo khoác dù gió 2 lớp",
                        "color", "Đen",
                        "size", "L",
                        "quantity", 1,
                        "unit_price_vnd", 359000
                ))
        ), adminToken).andExpect(status().isCreated()).andReturn();
        JsonNode order1Json = objectMapper.readTree(order1Res.getResponse().getContentAsString()).path("data");
        String order1Id = order1Json.path("id").asText();
        String order1Code = order1Json.path("order_code").asText();

        performPatch("/api/v1/orders/" + order1Id + "/review", Map.of("status", "CONFIRMED"), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        // Verify AK-01-BLACK-L stock deducted to 18
        performGet("/api/v1/catalog/variants/AK-01", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.variant_sku == 'AK-01-BLACK-L')].stock_quantity")
                        .value(org.hamcrest.Matchers.hasItem(18)));

        // 2. Customer comes back asking to exchange without specifying new model yet -> EXCHANGE_INTENT + EXCHANGE_GUIDE
        performPost("/api/v1/conversations-inbox/" + convId + "/messages", Map.of(
                "sender_type", "CUSTOMER",
                "message_text", "Shop ơi đơn này mình muốn đổi sang mẫu khác"
        ), adminToken).andExpect(status().isCreated());

        performPost("/api/v1/conversations-inbox/" + convId + "/ai-assist", Map.of("use_llm", false), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conversation.previous_draft_order_code").value(order1Code))
                .andExpect(jsonPath("$.data.m3_extraction.exchange_intent_detected").value(true))
                .andExpect(jsonPath("$.data.llm_assist.understood_intent").value("EXCHANGE_INTENT"))
                .andExpect(jsonPath("$.data.llm_assist.reply_mode").value("EXCHANGE_GUIDE"))
                .andExpect(jsonPath("$.data.llm_assist.referenced_order.order_code").value(order1Code))
                .andExpect(jsonPath("$.data.llm_assist.suggested_reply", containsString(order1Code)));

        // 3. Customer explicitly rejects old model & switches to PL-01 BLACK L -> cancel_intent MUST stay false, action = EXCHANGE_ORDER
        performPost("/api/v1/conversations-inbox/" + convId + "/messages", Map.of(
                "sender_type", "CUSTOMER",
                "message_text", "Thôi không lấy áo khoác nữa, đổi sang 1 áo polo cá sấu basic màu đen size L nhé"
        ), adminToken).andExpect(status().isCreated());

        performPost("/api/v1/conversations-inbox/" + convId + "/ai-assist", Map.of("use_llm", false), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.m3_extraction.exchange_intent_detected").value(true))
                .andExpect(jsonPath("$.data.m3_extraction.cancel_intent_detected").value(false))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].sku").value("PL-01"))
                .andExpect(jsonPath("$.data.m3_extraction.line_items[0].unit_price_vnd").value(219000))
                .andExpect(jsonPath("$.data.llm_assist.referenced_order.suggested_action").value("EXCHANGE_ORDER"))
                .andExpect(jsonPath("$.data.llm_assist.referenced_order.phone").value("0987111222"));

        // 4. Operator executes 1-click exchange -> order1 becomes RETURNED (AK-01 stock restored to 19), new EXCHANGE order created
        MvcResult exchangeRes = performPost("/api/v1/orders/" + order1Id + "/exchange", Map.of(
                "raw_message", "Thôi không lấy áo khoác nữa, đổi sang 1 áo polo cá sấu basic màu đen size L nhé",
                "source_conversation_id", convId,
                "items", List.of(Map.of(
                        "sku", "PL-01",
                        "raw_product_text", "Áo polo cá sấu basic",
                        "color", "Đen",
                        "size", "L",
                        "quantity", 1,
                        "unit_price_vnd", 219000
                ))
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order_type").value("EXCHANGE"))
                .andExpect(jsonPath("$.data.exchange_from_order_code").value(order1Code))
                .andExpect(jsonPath("$.data.phone").value("0987111222"))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"))
                .andReturn();
        String order2Id = objectMapper.readTree(exchangeRes.getResponse().getContentAsString()).path("data").path("id").asText();

        performGet("/api/v1/orders/" + order1Id, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RETURNED"));

        performGet("/api/v1/catalog/variants/AK-01", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.variant_sku == 'AK-01-BLACK-L')].stock_quantity")
                        .value(org.hamcrest.Matchers.hasItem(19)));

        // 5. Confirm order2 (PL-01 stock 26 -> 25), then test RETURN_INTENT -> RETURN_REQUESTED -> RETURNED (restores 25 -> 26)
        performPatch("/api/v1/orders/" + order2Id + "/review", Map.of("status", "CONFIRMED"), adminToken)
                .andExpect(status().isOk());

        performPost("/api/v1/conversations-inbox/" + convId + "/messages", Map.of(
                "sender_type", "CUSTOMER",
                "message_text", "Áo polo này mình mặc rộng quá, cho mình trả hàng hoàn lại đơn nhé"
        ), adminToken).andExpect(status().isCreated());

        performPost("/api/v1/conversations-inbox/" + convId + "/ai-assist", Map.of("use_llm", false), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.m3_extraction.return_intent_detected").value(true))
                .andExpect(jsonPath("$.data.llm_assist.understood_intent").value("RETURN_INTENT"))
                .andExpect(jsonPath("$.data.llm_assist.reply_mode").value("RETURN_GUIDE"))
                .andExpect(jsonPath("$.data.llm_assist.referenced_order.suggested_action").value("MARK_RETURNED"));

        performPatch("/api/v1/orders/" + order2Id + "/review", Map.of(
                "status", "RETURN_REQUESTED",
                "note", "Áo rộng"
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RETURN_REQUESTED"));

        performPatch("/api/v1/orders/" + order2Id + "/review", Map.of(
                "status", "RETURNED",
                "note", "Đã nhận hàng hoàn về kho"
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RETURNED"));

        performGet("/api/v1/catalog/variants/PL-01", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.variant_sku == 'PL-01-BLACK-L')].stock_quantity")
                        .value(org.hamcrest.Matchers.hasItem(26)));
    }
}
