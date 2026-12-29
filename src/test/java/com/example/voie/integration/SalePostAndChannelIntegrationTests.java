package com.example.voie.integration;

import com.example.voie.repository.DraftOrderRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class SalePostAndChannelIntegrationTests extends BaseIntegrationTest {

    @Autowired
    private DraftOrderRepository draftOrderRepository;

    @Autowired
    private com.example.voie.repository.SalePostRepository salePostRepository;

    @Test
    @DisplayName("Module 9: RBAC, Intent classification (BR-9.1), Product inheritance (BR-9.2), Follow-up merge (BR-9.4), Approve/Regenerate/Skip (BR-9.3)")
    void salePostCommentsAndDraftOrderFlow() throws Exception {
        // Ensure zero mock/demo sale posts exist after Flyway clean migration
        assertEquals(0, salePostRepository.count());

        String adminToken = loginAndGetAccessToken("admin", "Admin@123");
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        // Staff lacks PERM_POST_WRITE -> 403 when trying to create post
        performPost("/api/v1/posts", Map.of(
                "product_sku", "AT-01",
                "title", "Áo thun Test Staff",
                "content", "Nội dung test"
        ), staffToken)
                .andExpect(status().isForbidden());

        // Admin creates sale post linked to AT-01
        MvcResult createPostRes = performPost("/api/v1/posts", Map.of(
                "post_code", "POST-INT-01",
                "platform", "INTERNAL",
                "product_sku", "AT-01",
                "title", "Áo thun basic test tích hợp",
                "content", "Đủ màu Đen, Trắng size S-XL giá 159k",
                "price_vnd", 159000,
                "auto_reply_enabled", true,
                "auto_create_order_enabled", true,
                "status", "PUBLISHED"
        ), adminToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.post_code").value("POST-INT-01"))
                .andExpect(jsonPath("$.data.product_sku").value("AT-01"))
                .andReturn();

        String postId = objectMapper.readTree(createPostRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        long ordersBefore = draftOrderRepository.count();

        // 1. OUT_OF_CATALOG comment
        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Quần Jean",
                "comment_text", "Shop có bán quần jean không ạ?"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("OUT_OF_CATALOG"))
                .andExpect(jsonPath("$.data.reply_status").value("PENDING"))
                .andExpect(jsonPath("$.data.draft_order_code").isEmpty());

        // 2. PRODUCT_INQUIRY comment
        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Hỏi Giá",
                "comment_text", "Áo này giá bao nhiêu và có freeship không shop?",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("PRODUCT_INQUIRY"))
                .andExpect(jsonPath("$.data.reply_status").value("PENDING"))
                .andExpect(jsonPath("$.data.ai_reply_text", containsString("159")));

        // 3. GENERAL_CHAT comment
        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Khen",
                "comment_text", "Áo nhìn đẹp quá shop ơi",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("GENERAL_CHAT"))
                .andExpect(jsonPath("$.data.reply_status").value("PENDING"));

        // 4. ORDER_INTENT without mentioning shirt name -> inherits AT-01 from post (BR-9.2)
        MvcResult firstOrderCmtRes = performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Nguyễn Thị Lan",
                "comment_text", "Lấy 2 cái màu đen size L 0912345678",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("ORDER_INTENT"))
                .andExpect(jsonPath("$.data.reply_status").value("DRAFT_GENERATED"))
                .andExpect(jsonPath("$.data.extracted_fields.sku").value("AT-01"))
                .andExpect(jsonPath("$.data.extracted_fields.inherited_from_post").value(true))
                .andExpect(jsonPath("$.data.draft_order_code").isNotEmpty())
                .andReturn();

        JsonNode firstOrderCmt = objectMapper.readTree(firstOrderCmtRes.getResponse().getContentAsString()).path("data");
        String firstCmtId = firstOrderCmt.path("id").asText();
        String firstOrderId = firstOrderCmt.path("draft_order_id").asText();
        String firstOrderCode = firstOrderCmt.path("draft_order_code").asText();
        assertEquals(ordersBefore + 1, draftOrderRepository.count());

        // 5. Follow-up comment from same customer adding shipping address -> merges into existing DraftOrder (BR-9.4)
        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Nguyễn Thị Lan",
                "parent_comment_id", firstCmtId,
                "comment_text", "Giao giúp mình về 12 Nguyễn Trãi Thanh Xuân Hà Nội nhé",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("ORDER_INTENT"))
                .andExpect(jsonPath("$.data.draft_order_id").value(firstOrderId))
                .andExpect(jsonPath("$.data.draft_order_code").value(firstOrderCode));

        // Ensure NO duplicate DraftOrder was created on merge
        assertEquals(ordersBefore + 1, draftOrderRepository.count());
        var mergedOrder = draftOrderRepository.findById(firstOrderId).orElseThrow();
        assertEquals("0912345678", mergedOrder.getPhone());

        // Public storefront comments hide unapproved drafts & private fields before approval
        MvcResult publicBeforeApproval = performGet("/api/v1/posts/" + postId + "/public-comments?page=0&size=20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].shop_reply_text").isEmpty())
                .andReturn();
        assertFalse(publicBeforeApproval.getResponse().getContentAsString().contains("0912345678"));
        assertFalse(publicBeforeApproval.getResponse().getContentAsString().contains(firstOrderCode));

        // 6. Staff approves & edits INTERNAL comment reply -> REPLIED (BR-9.3)
        performPost("/api/v1/posts/" + postId + "/comments/" + firstCmtId + "/approve-reply", Map.of(
                "reply_text", "Dạ shop đã lên đơn " + firstOrderCode + " cho chị Lan ạ!"
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reply_status").value("REPLIED"))
                .andExpect(jsonPath("$.data.replied_at").isNotEmpty());

        // Public storefront now exposes only approved shop_reply_text, still keeping phone/order private
        MvcResult publicAfterApproval = performGet("/api/v1/posts/" + postId + "/public-comments?page=0&size=20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == '" + firstCmtId + "')].shop_reply_text")
                        .value(org.hamcrest.Matchers.hasItem("Dạ shop đã lên đơn " + firstOrderCode + " cho chị Lan ạ!")))
                .andReturn();
        assertFalse(publicAfterApproval.getResponse().getContentAsString().contains("0912345678"));

        // 7. Staff regenerates AI reply cleanly
        performPost("/api/v1/posts/" + postId + "/comments/" + firstCmtId + "/regenerate-reply", Map.of(
                "use_llm", false
        ), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ai_provider_used").value("offline_fallback"))
                .andExpect(jsonPath("$.data.reply_status").value("DRAFT_GENERATED"));

        // 8. Disable auto_reply_enabled -> new comments marked SKIPPED
        performPatch("/api/v1/posts/" + postId, Map.of(
                "auto_reply_enabled", false
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.auto_reply_enabled").value(false));

        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Im Lặng",
                "comment_text", "Còn size M không shop?"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reply_status").value("SKIPPED"));

        // 8b. Staff triggers manual DraftOrder creation and Inbox escalation from comment (for 3-col Column 3)
        performPatch("/api/v1/posts/" + postId, Map.of(
                "auto_create_order_enabled", false
        ), adminToken)
                .andExpect(status().isOk());

        MvcResult manualCmtRes = performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Cần Inbox",
                "comment_text", "Cho mình 1 áo trắng size L nhé",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.draft_order_id").isEmpty())
                .andReturn();
        String manualCmtId = objectMapper.readTree(manualCmtRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        performPost("/api/v1/posts/" + postId + "/comments/" + manualCmtId + "/draft-order", Map.of(), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft_order_code").isNotEmpty())
                .andExpect(jsonPath("$.data.reply_status").value("DRAFT_GENERATED"));

        MvcResult escalateRes1 = performPost(
                "/api/v1/posts/" + postId + "/comments/" + manualCmtId + "/escalate-inbox",
                Map.of(),
                staffToken
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNotEmpty())
                .andExpect(jsonPath("$.data.customer_name").value("Khách Cần Inbox"))
                .andExpect(jsonPath("$.data.linked_draft_order_code").isNotEmpty())
                .andReturn();
        String escalatedConvId = objectMapper.readTree(escalateRes1.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Calling escalate-inbox a second time reuses the exact same ConversationSession
        performPost("/api/v1/posts/" + postId + "/comments/" + manualCmtId + "/escalate-inbox", Map.of(), staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(escalatedConvId));

        // Channel status & queue filter endpoints work for Staff
        performGet("/api/v1/posts/channel-status", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.facebook_connected").isBoolean());

        performGet("/api/v1/posts?queue=PENDING&page=0&size=20", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == '" + postId + "')].pending_comment_count").isNotEmpty());

        // 8c. Re-enable auto_reply_enabled & test public /shop Customer Inbox + bidirectional Pancake AI sync
        performPatch("/api/v1/posts/" + postId, Map.of(
                "auto_reply_enabled", true
        ), adminToken).andExpect(status().isOk());

        performPost("/api/v1/posts/" + postId + "/comments/" + manualCmtId + "/shop-inbox", Map.of(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conversation_id").value(escalatedConvId))
                .andExpect(jsonPath("$.data.comment_id").value(manualCmtId));

        // Approve comment reply AFTER conversation already exists -> must sync into Inbox STAFF messages
        performPost("/api/v1/posts/" + postId + "/comments/" + manualCmtId + "/approve-reply", Map.of(
                "reply_text", "Dạ shop đã nhận đơn áo trắng size L cho mình, nhắn thêm SĐT giúp shop nhé!"
        ), staffToken)
                .andExpect(status().isOk());

        performGet("/api/v1/posts/" + postId + "/comments/" + manualCmtId + "/shop-inbox")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages[?(@.sender_type == 'STAFF')].message_text")
                        .value(org.hamcrest.Matchers.hasItem("Dạ shop đã nhận đơn áo trắng size L cho mình, nhắn thêm SĐT giúp shop nhé!")));

        performPost("/api/v1/posts/" + postId + "/comments/" + manualCmtId + "/shop-inbox/messages", Map.of(
                "author_name", "Khách Cần Inbox",
                "message_text", "SĐT mình 0912888999, giao về 25 Chùa Bộc Hà Nội nha shop"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.conversation_id").value(escalatedConvId))
                .andExpect(jsonPath("$.data.messages[?(@.sender_name == 'Trợ lý AI VOIE')].sender_type")
                        .value(org.hamcrest.Matchers.hasItem("STAFF")));

        // Verify staff sees customer's new private Inbox turn, unread_count == 1 & AI did NOT ask "nhiều dòng áo"
        performGet("/api/v1/conversations-inbox/" + escalatedConvId, staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unread_count").value(1))
                .andExpect(jsonPath("$.data.ai_summary", containsString("AT-01")));

        // Staff replies manually in Pancake AI -> Customer immediately reads staff reply inside /shop Inbox
        performPost("/api/v1/conversations-inbox/" + escalatedConvId + "/messages", Map.of(
                "sender_type", "STAFF",
                "message_text", "Dạ VOIE đã nhận được SĐT 0912888999 và địa chỉ, shop lên đơn ngay ạ!"
        ), staffToken)
                .andExpect(status().isCreated());

        performGet("/api/v1/posts/" + postId + "/comments/" + manualCmtId + "/shop-inbox")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages[?(@.sender_type == 'STAFF')].message_text")
                        .value(org.hamcrest.Matchers.hasItem("Dạ VOIE đã nhận được SĐT 0912888999 và địa chỉ, shop lên đơn ngay ạ!")));

        // 8d. Customer can also start a direct Inbox thread -> includes AI Shop greeting immediately
        MvcResult directOpenRes = performPost("/api/v1/posts/" + postId + "/shop-inbox", Map.of(
                "customer_name", "Thu Trang"
        ), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customer_name").value("Thu Trang"))
                .andExpect(jsonPath("$.data.thread_token").isNotEmpty())
                .andExpect(jsonPath("$.data.messages[?(@.sender_name == 'Trợ lý AI VOIE')].sender_type")
                        .value(org.hamcrest.Matchers.hasItem("STAFF")))
                .andReturn();
        String threadToken = objectMapper.readTree(directOpenRes.getResponse().getContentAsString())
                .path("data").path("thread_token").asText();

        performGet("/api/v1/posts/" + postId + "/shop-inbox?thread_token=" + threadToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customer_name").value("Thu Trang"));

        // 9. Archive post -> blocks new customer comments (CMT_004)
        performPatch("/api/v1/posts/" + postId, Map.of(
                "status", "ARCHIVED"
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"));

        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Muộn",
                "comment_text", "Lấy 1 áo đen"
        ), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("CMT_004"));

        // 10. Deleting a post removes it cleanly (Staff forbidden, Admin allowed)
        mockMvc.perform(delete("/api/v1/posts/" + postId)
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/posts/" + postId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        assertFalse(salePostRepository.existsById(postId));
    }

    @Test
    @DisplayName("Module 10: Channel masking (BR-10.4), verify challenge (BR-10.1), webhook idempotency (BR-10.3)")
    void channelConfigMaskingVerifyAndWebhookIdempotency() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        // Staff lacks PERM_ADMIN_MANAGE -> 403
        performGet("/api/v1/channels", staffToken)
                .andExpect(status().isForbidden());

        // Sync when no Facebook channel has token -> 400 (no mock fallback)
        performPost("/api/v1/posts/sync-facebook", Map.of(), adminToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("COM_001"));

        // Create a real linked Facebook post in test DB before receiving webhook event
        performPost("/api/v1/posts", Map.of(
                "post_code", "POST-FB-TEST",
                "external_post_id", "fb_post_webhook_test_01",
                "platform", "FACEBOOK",
                "product_sku", "AT-01",
                "title", "Áo thun cổ tròn basic Cotton 100%",
                "content", "Đủ màu Đen, Trắng size S-XL giá 159k",
                "price_vnd", 159000,
                "status", "PUBLISHED"
        ), adminToken).andExpect(status().isCreated());

        // Publish-to-facebook requires valid FB channel & fails on invalid Graph token rather than faking ID
        String rawSecretToken = "EAAG_LONG_SECRET_PAGE_TOKEN_7890";
        MvcResult upsertRes = performPost("/api/v1/channels", Map.of(
                "platform", "FACEBOOK",
                "page_id", "fb_page_9988",
                "page_name", "VOIE Flagship Test Page",
                "access_token", rawSecretToken,
                "verify_token", "voie_channel_verify_99",
                "webhook_enabled", true
        ), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONNECTED"))
                .andExpect(jsonPath("$.data.has_access_token").value(true))
                .andExpect(jsonPath("$.data.access_token").value("EAAG...****7890"))
                .andReturn();

        String channelId = objectMapper.readTree(upsertRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Ensure GET /channels never exposes full access_token
        MvcResult listRes = performGet("/api/v1/channels", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].access_token", not(containsString("LONG_SECRET"))))
                .andReturn();
        assertFalse(listRes.getResponse().getContentAsString().contains(rawSecretToken));

        // Verify challenge succeeds with both channel DB token and test env token
        mockMvc.perform(get("/api/v1/webhooks/facebook")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "voie_channel_verify_99")
                        .param("hub.challenge", "CHALLENGE_DB_OK"))
                .andExpect(status().isOk())
                .andExpect(content().string("CHALLENGE_DB_OK"));

        mockMvc.perform(get("/api/v1/webhooks/facebook")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "voie_test_verify_token")
                        .param("hub.challenge", "CHALLENGE_ENV_OK"))
                .andExpect(status().isOk())
                .andExpect(content().string("CHALLENGE_ENV_OK"));

        // Wrong verify token -> 403 FB_002
        mockMvc.perform(get("/api/v1/webhooks/facebook")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "wrong_token")
                        .param("hub.challenge", "FAIL"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error_code").value("FB_002"));

        // Send Facebook Webhook comment event on real linked post
        String webhookPayload = """
                {
                  "object": "page",
                  "entry": [
                    {
                      "id": "fb_page_9988",
                      "changes": [
                        {
                          "field": "feed",
                          "value": {
                            "item": "comment",
                            "verb": "add",
                            "comment_id": "fb_cmt_uniq_001",
                            "post_id": "fb_post_webhook_test_01",
                            "parent_id": "fb_post_webhook_test_01",
                            "message": "Lấy 1 cái trắng size L 0987654321",
                            "from": { "id": "fb_user_555", "name": "Trần Minh" }
                          }
                        },
                        {
                          "field": "feed",
                          "value": {
                            "item": "comment",
                            "verb": "add",
                            "comment_id": "fb_cmt_own_page_echo",
                            "post_id": "fb_post_webhook_test_01",
                            "parent_id": "fb_post_webhook_test_01",
                            "message": "Shop đã gửi inbox cho bạn nhé",
                            "from": { "id": "fb_page_9988", "name": "VOIE Flagship Test Page" }
                          }
                        }
                      ]
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/v1/webhooks/facebook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("EVENT_RECEIVED"))
                .andExpect(jsonPath("$.data.received_events").value(2))
                .andExpect(jsonPath("$.data.processed_comments").value(1))
                .andExpect(jsonPath("$.data.skipped_events").value(1))
                .andExpect(jsonPath("$.data.comments[0].intent").value("ORDER_INTENT"))
                .andExpect(jsonPath("$.data.comments[0].reply_status").value("DRAFT_GENERATED"))
                .andExpect(jsonPath("$.data.comments[0].draft_order_code").isNotEmpty());

        // Replay exact same webhook event -> idempotency skips duplicate creation (BR-10.3)
        mockMvc.perform(post("/api/v1/webhooks/facebook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("EVENT_RECEIVED"))
                .andExpect(jsonPath("$.data.processed_comments").value(0))
                .andExpect(jsonPath("$.data.skipped_events").value(2));

        // Toggle webhook off updates status & disables DB verify token check
        performPatch("/api/v1/channels/" + channelId + "/webhook?enabled=false", Map.of(), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.webhook_enabled").value(false))
                .andExpect(jsonPath("$.data.status").value("CONFIGURED"));

        // Staff lacks PERM_ADMIN_MANAGE -> 403 on channel sync; internal channel without token -> 400
        performPost("/api/v1/channels/" + channelId + "/sync", Map.of(), staffToken)
                .andExpect(status().isForbidden());

        MvcResult noTokenChannelRes = performPost("/api/v1/channels", Map.of(
                "platform", "FACEBOOK",
                "page_id", "fb_page_no_token",
                "page_name", "Page Chưa Token",
                "webhook_enabled", false
        ), adminToken)
                .andExpect(status().isOk())
                .andReturn();
        String noTokenChannelId = objectMapper.readTree(noTokenChannelRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        performPost("/api/v1/channels/" + noTokenChannelId + "/sync", Map.of(), adminToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("COM_001"));

        // Delete channel works cleanly for admin & forbidden for staff
        mockMvc.perform(delete("/api/v1/channels/" + noTokenChannelId)
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/channels/" + noTokenChannelId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Variant validation: Rejects missing, unlisted, paused, or 0-variant orders in SalePost comments & DraftOrders")
    void salePostVariantValidationBlocksUnavailableDraftOrders() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        // Create sale post linked to AT-01 (seeded active variants: BLACK-M/L, WHITE-M/L, NAVY-XL)
        MvcResult createPostRes = performPost("/api/v1/posts", Map.of(
                "post_code", "POST-VAR-CHK",
                "platform", "INTERNAL",
                "product_sku", "AT-01",
                "title", "Áo thun kiểm tra biến thể",
                "content", "Chỉ có Trắng/Đen size M-L và Xanh navy size XL",
                "price_vnd", 159000,
                "auto_reply_enabled", true,
                "auto_create_order_enabled", true,
                "status", "PUBLISHED"
        ), adminToken)
                .andExpect(status().isCreated())
                .andReturn();
        String postId = objectMapper.readTree(createPostRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        long ordersBefore = draftOrderRepository.count();

        // 1. Missing combo on AT-01: Trắng size XL does not exist -> NO DraftOrder created & manual 400 VAR_003
        MvcResult missingComboRes = performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Trắng XL",
                "comment_text", "Lấy 1 cái trắng size XL 0987654321",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("ORDER_INTENT"))
                .andExpect(jsonPath("$.data.reply_status").value("PENDING"))
                .andExpect(jsonPath("$.data.draft_order_id").isEmpty())
                .andExpect(jsonPath("$.data.draft_order_code").isEmpty())
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable").value(true))
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable_reason", containsString("Trắng")))
                .andExpect(jsonPath("$.data.ai_reply_text", containsString("Trắng")))
                .andReturn();
        String missingComboCmtId = objectMapper.readTree(missingComboRes.getResponse().getContentAsString())
                .path("data").path("id").asText();
        assertEquals(ordersBefore, draftOrderRepository.count());

        performPost("/api/v1/posts/" + postId + "/comments/" + missingComboCmtId + "/draft-order", Map.of(), staffToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("VAR_003"))
                .andExpect(jsonPath("$.message", containsString("Trắng")));

        // 2. Unlisted color ("màu đỏ") -> NO DraftOrder & manual 400 VAR_003
        MvcResult unlistedColorRes = performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Màu Đỏ",
                "comment_text", "Cho em 1 cái màu đỏ size M sđt 0912345679",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("ORDER_INTENT"))
                .andExpect(jsonPath("$.data.reply_status").value("PENDING"))
                .andExpect(jsonPath("$.data.draft_order_id").isEmpty())
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable").value(true))
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable_reason", containsString("đỏ")))
                .andReturn();
        String unlistedColorCmtId = objectMapper.readTree(unlistedColorRes.getResponse().getContentAsString())
                .path("data").path("id").asText();
        assertEquals(ordersBefore, draftOrderRepository.count());

        performPost("/api/v1/posts/" + postId + "/comments/" + unlistedColorCmtId + "/draft-order", Map.of(), staffToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("VAR_003"));

        // 3. Unlisted size ("XS") -> NO DraftOrder & manual 400 VAR_003
        MvcResult unlistedSizeRes = performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Size XS",
                "comment_text", "Cho em 1 cái trắng size XS sđt 0912345670",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("ORDER_INTENT"))
                .andExpect(jsonPath("$.data.reply_status").value("PENDING"))
                .andExpect(jsonPath("$.data.draft_order_id").isEmpty())
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable").value(true))
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable_reason", containsString("XS")))
                .andReturn();
        String unlistedSizeCmtId = objectMapper.readTree(unlistedSizeRes.getResponse().getContentAsString())
                .path("data").path("id").asText();
        assertEquals(ordersBefore, draftOrderRepository.count());

        performPost("/api/v1/posts/" + postId + "/comments/" + unlistedSizeCmtId + "/draft-order", Map.of(), staffToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("VAR_003"));

        // 4. Follow-up comment merging invalid size into parent color ("Trắng" + "XL") -> does NOT corrupt parent DraftOrder
        MvcResult parentValidRes = performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Nối Size Lệch",
                "comment_text", "Cho mình 1 áo trắng sđt 0988777666",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.draft_order_code").isNotEmpty())
                .andReturn();
        JsonNode parentData = objectMapper.readTree(parentValidRes.getResponse().getContentAsString()).path("data");
        String parentCmtId = parentData.path("id").asText();
        String parentOrderId = parentData.path("draft_order_id").asText();
        assertEquals(ordersBefore + 1, draftOrderRepository.count());

        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Nối Size Lệch",
                "parent_comment_id", parentCmtId,
                "comment_text", "Lấy size XL nha shop",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("ORDER_INTENT"))
                .andExpect(jsonPath("$.data.reply_status").value("PENDING"))
                .andExpect(jsonPath("$.data.draft_order_id").isEmpty())
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable").value(true));

        var untouchedOrder = draftOrderRepository.findById(parentOrderId).orElseThrow();
        assertEquals(1, untouchedOrder.getItems().size());
        assertEquals(null, untouchedOrder.getItems().get(0).getSize());

        // 5. Paused variant (active = false on AT-01-BLACK-M) -> blocked from creating DraftOrder
        MvcResult at01VariantsRes = performGet("/api/v1/catalog/variants/AT-01", staffToken)
                .andExpect(status().isOk())
                .andReturn();
        String blackMId = null;
        for (JsonNode node : objectMapper.readTree(at01VariantsRes.getResponse().getContentAsString()).path("data")) {
            if ("AT-01-BLACK-M".equals(node.path("variant_sku").asText())) {
                blackMId = node.path("id").asText();
                break;
            }
        }
        performPatch("/api/v1/catalog/variants/" + blackMId + "/status?active=false", null, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Khách Biến Thể Tạm Ngưng",
                "comment_text", "Lấy 1 cái đen size M 0987654322",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("ORDER_INTENT"))
                .andExpect(jsonPath("$.data.reply_status").value("PENDING"))
                .andExpect(jsonPath("$.data.draft_order_id").isEmpty())
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable").value(true))
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable_reason", containsString("tạm ngưng")));

        // 6. Product with 0 active variants -> blocked even without explicit color/size
        performPost("/api/v1/catalog/products", Map.of(
                "sku", "AT-EMPTY-VAR",
                "category_id", "CAT-AT",
                "name", "Áo thun chưa có biến thể"
        ), adminToken).andExpect(status().isOk());

        MvcResult emptyVarPostRes = performPost("/api/v1/posts", Map.of(
                "post_code", "POST-EMPTY-VAR",
                "platform", "INTERNAL",
                "product_sku", "AT-EMPTY-VAR",
                "title", "Áo chưa tạo biến thể",
                "content", "Bài test chưa có biến thể mở bán",
                "price_vnd", 199000,
                "auto_reply_enabled", true,
                "auto_create_order_enabled", true,
                "status", "PUBLISHED"
        ), adminToken).andExpect(status().isCreated()).andReturn();
        String emptyVarPostId = objectMapper.readTree(emptyVarPostRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        performPost("/api/v1/posts/" + emptyVarPostId + "/comments", Map.of(
                "author_name", "Khách Hàng Mới",
                "comment_text", "Cho mình 1 cái nhé 0987654323",
                "use_llm", false
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.draft_order_id").isEmpty())
                .andExpect(jsonPath("$.data.extracted_fields.variant_unavailable").value(true));

        // 7. Direct DraftOrder POST API rejects missing variant combo with 400 VAR_003
        performPost("/api/v1/orders", Map.of(
                "raw_message", "Lấy 1 áo AT-01 màu trắng size XL 0987654321",
                "customer_name", "Khách API Trực Tiếp",
                "phone", "0987654321",
                "items", java.util.List.of(Map.of(
                        "sku", "AT-01",
                        "raw_product_text", "Áo thun basic",
                        "quantity", 1,
                        "color", "Trắng",
                        "size", "XL"
                ))
        ), staffToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("VAR_003"))
                .andExpect(jsonPath("$.message", containsString("Trắng")));

        // 8. Direct DraftOrder POST API auto-fills unit_price_vnd and total_amount_vnd when omitted
        performPost("/api/v1/orders", Map.of(
                "raw_message", "Lấy 2 áo AT-01 không cần nhập tay giá",
                "customer_name", "Khách Tự Điền Giá",
                "phone", "0987654321",
                "shipping_address", "12 Nguyễn Trãi Thanh Xuân Hà Nội",
                "items", java.util.List.of(Map.of(
                        "sku", "AT-01",
                        "raw_product_text", "Áo thun basic",
                        "quantity", 2
                ))
        ), staffToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.items[0].unit_price_vnd").value(159000))
                .andExpect(jsonPath("$.data.total_amount_vnd").value(318000));
    }

    @Test
    @DisplayName("Shop Inbox: Automatically replies with out-of-stock / unavailable notice and alternatives")
    void shopInboxAutoRepliesWhenVariantOutOfStockOrUnavailable() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        MvcResult postRes = performPost("/api/v1/posts", Map.of(
                "post_code", "POST-INBOX-OOS",
                "platform", "INTERNAL",
                "product_sku", "AT-01",
                "title", "Áo thun kiểm tra Inbox hết hàng",
                "content", "Bài test nhắn tin Shop Inbox",
                "price_vnd", 159000,
                "auto_reply_enabled", true,
                "auto_create_order_enabled", true,
                "status", "PUBLISHED"
        ), adminToken)
                .andExpect(status().isCreated())
                .andReturn();
        String postId = objectMapper.readTree(postRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // 1. Missing combo in Inbox (Trắng size XL does not exist for AT-01) -> auto replies + lists in-stock variants
        performPost("/api/v1/posts/" + postId + "/shop-inbox/messages", Map.of(
                "author_name", "Minh Inbox",
                "thread_token", "tok-missing-combo-01",
                "message_text", "Cho mình lấy 1 cái trắng size XL"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.messages[?(@.sender_type == 'STAFF')].message_text")
                        .value(org.hamcrest.Matchers.hasItem(containsString("Trắng"))));

        // 2. Zero-stock variant (NAVY XL has stock=0 in seed) -> auto replies notifying out of stock
        performPost("/api/v1/posts/" + postId + "/shop-inbox/messages", Map.of(
                "author_name", "Lan Inbox",
                "thread_token", "tok-zero-stock-02",
                "message_text", "Áo này còn màu xanh navy size XL không?"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.messages[?(@.sender_type == 'STAFF')].message_text")
                        .value(org.hamcrest.Matchers.hasItem(containsString("AT-01-NAVY-XL"))));

        // 3. Unlisted color ("màu đỏ") -> auto replies notifying color is not in variants
        performPost("/api/v1/posts/" + postId + "/shop-inbox/messages", Map.of(
                "author_name", "Huy Inbox",
                "thread_token", "tok-unlisted-color-03",
                "message_text", "Lấy 1 cái màu đỏ size M"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.messages[?(@.sender_type == 'STAFF')].message_text")
                        .value(org.hamcrest.Matchers.hasItem(containsString("đỏ"))));

        // 4. Even when post auto_reply_enabled = false, Shop Inbox still replies on unavailable/out-of-stock requests
        performPatch("/api/v1/posts/" + postId, Map.of("auto_reply_enabled", false), adminToken)
                .andExpect(status().isOk());

        performPost("/api/v1/posts/" + postId + "/shop-inbox/messages", Map.of(
                "author_name", "Nam Inbox",
                "thread_token", "tok-autoreply-off-04",
                "message_text", "Lấy 1 cái trắng size XL nhé"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.messages[?(@.sender_type == 'STAFF')].message_text")
                        .value(org.hamcrest.Matchers.hasItem(containsString("Trắng"))));

        // 5. Product with 0 active variants -> welcome & customer message both inform out of stock + alternatives
        performPost("/api/v1/catalog/products", Map.of(
                "sku", "AT-EMPTY-INBOX",
                "category_id", "CAT-AT",
                "name", "Áo thun hết biến thể Inbox"
        ), adminToken).andExpect(status().isOk());

        MvcResult emptyPostRes = performPost("/api/v1/posts", Map.of(
                "post_code", "POST-EMPTY-INBOX",
                "platform", "INTERNAL",
                "product_sku", "AT-EMPTY-INBOX",
                "title", "Áo hết biến thể mở bán",
                "content", "Bài test 0 biến thể",
                "price_vnd", 189000,
                "status", "PUBLISHED"
        ), adminToken).andExpect(status().isCreated()).andReturn();
        String emptyPostId = objectMapper.readTree(emptyPostRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        performPost("/api/v1/posts/" + emptyPostId + "/shop-inbox", Map.of(
                "customer_name", "Thảo Inbox",
                "thread_token", "tok-empty-var-05"
        ), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages[?(@.sender_type == 'STAFF')].message_text")
                        .value(org.hamcrest.Matchers.hasItem(containsString("tạm hết"))));

        performPost("/api/v1/posts/" + emptyPostId + "/shop-inbox/messages", Map.of(
                "author_name", "Thảo Inbox",
                "thread_token", "tok-empty-var-05",
                "message_text", "Cho mình 1 cái nhé"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.messages[?(@.sender_type == 'STAFF')].message_text")
                        .value(org.hamcrest.Matchers.hasItem(containsString("chưa có biến thể"))));
    }

    @Test
    @DisplayName("SalePost comments detect RETURN_INTENT and EXCHANGE_INTENT and link existing customer orders")
    void salePostCommentsHandleReturnAndExchangeIntents() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        MvcResult postRes = performPost("/api/v1/posts", Map.of(
                "post_code", "POST-RET-EXCH",
                "platform", "INTERNAL",
                "product_sku", "AT-01",
                "title", "Áo thun cổ tròn test trả đổi",
                "content", "Đủ màu Đen/Trắng size M/L giá 159k",
                "price_vnd", 159000,
                "auto_reply_enabled", true,
                "auto_create_order_enabled", true,
                "status", "PUBLISHED"
        ), adminToken).andExpect(status().isCreated()).andReturn();
        String postId = objectMapper.readTree(postRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // 1. Customer orders AT-01 via comment -> draft order created
        MvcResult cmtOrderRes = performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Mai Trả Đổi",
                "comment_text", "Lấy 1 cái màu đen size L 0912333444 15 Cầu Giấy Hà Nội"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("ORDER_INTENT"))
                .andExpect(jsonPath("$.data.draft_order_code").isNotEmpty())
                .andReturn();
        String orderCode = objectMapper.readTree(cmtOrderRes.getResponse().getContentAsString())
                .path("data").path("draft_order_code").asText();

        // 2. Customer comments to exchange to a different SKU (PL-01) -> EXCHANGE_INTENT + updates order without inheriting AT-01
        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Mai Trả Đổi",
                "comment_text", "Cho em đổi sang áo polo cá sấu basic màu đen size L nhé shop"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("EXCHANGE_INTENT"))
                .andExpect(jsonPath("$.data.draft_order_code").value(orderCode))
                .andExpect(jsonPath("$.data.ai_reply_text", containsString(orderCode)));

        // 3. Customer comments to return the order -> RETURN_INTENT + linked to same orderCode
        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Mai Trả Đổi",
                "comment_text", "Hàng bị lỗi cho em trả hàng hoàn đơn nha shop"
        ), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.intent").value("RETURN_INTENT"))
                .andExpect(jsonPath("$.data.draft_order_code").value(orderCode))
                .andExpect(jsonPath("$.data.ai_reply_text", containsString(orderCode)));
    }
}
