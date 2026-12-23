package com.example.voie.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class ReportDashboardIntegrationTests extends BaseIntegrationTest {

    @Test
    @DisplayName("Dashboard analytics endpoint requires auth and aggregates real orders, revenue, chart series, and comments")
    void dashboardAnalyticsRealDataFlow() throws Exception {
        performGet("/api/v1/reports/dashboard")
                .andExpect(status().isUnauthorized());

        String adminToken = loginAndGetAccessToken("admin", "Admin@123");
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        // Create a real sale post + customer comment
        MvcResult postResult = performPost("/api/v1/posts", Map.of(
                "post_code", "POST-DASH-01",
                "platform", "INTERNAL",
                "product_sku", "AT-01",
                "title", "Áo thun VOIE Cotton 100%",
                "content", "Mở bán áo thun cotton 159k",
                "price_vnd", 159000,
                "auto_reply_enabled", false,
                "auto_create_order_enabled", false,
                "status", "PUBLISHED"
        ), adminToken).andExpect(status().isCreated()).andReturn();
        String postId = objectMapper.readTree(postResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        performPost("/api/v1/posts/" + postId + "/comments", Map.of(
                "author_name", "Nguyễn Văn Dashboard",
                "comment_text", "Cho mình 2 áo thun đen size L nhé",
                "platform", "INTERNAL"
        ), adminToken).andExpect(status().isCreated());

        // Create 2 draft orders and confirm 1
        MvcResult order1Result = performPost("/api/v1/orders", Map.of(
                "raw_message", "Cho mình 2 áo thun đen size L sdt 0912345678",
                "customer_name", "Nguyễn Văn Dashboard",
                "phone", "0912345678",
                "shipping_address", "12 Nguyễn Trãi, Hà Nội",
                "items", List.of(Map.of(
                        "sku", "AT-01",
                        "raw_product_text", "áo thun",
                        "color", "DEN",
                        "size", "L",
                        "quantity", 2,
                        "unit_price_vnd", 159000
                ))
        ), adminToken).andExpect(status().isCreated()).andReturn();

        JsonNode order1Node = objectMapper.readTree(order1Result.getResponse().getContentAsString()).path("data");
        String order1Id = order1Node.path("id").asText();

        performPatch("/api/v1/orders/" + order1Id + "/review", Map.of(
                "status", "CONFIRMED",
                "note", "Chốt đơn test dashboard"
        ), adminToken).andExpect(status().isOk());

        performPost("/api/v1/orders", Map.of(
                "raw_message", "1 polo trắng size XL",
                "customer_name", "Trần Thị Dashboard",
                "items", List.of(Map.of(
                        "sku", "PL-01",
                        "raw_product_text", "áo polo",
                        "color", "TRANG",
                        "size", "XL",
                        "quantity", 1,
                        "unit_price_vnd", 199000
                ))
        ), staffToken).andExpect(status().isCreated());

        // Verify 7d dashboard
        performGet("/api/v1/reports/dashboard?range=7d", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.range").value("7d"))
                .andExpect(jsonPath("$.data.range_label").value("7 ngày qua"))
                .andExpect(jsonPath("$.data.kpis.total_comments", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.kpis.total_orders", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.kpis.confirmed_orders", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.kpis.pending_orders", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.kpis.confirmed_revenue_vnd", greaterThanOrEqualTo(318000)))
                .andExpect(jsonPath("$.data.chart_points", hasSize(7)))
                .andExpect(jsonPath("$.data.top_products[0].sku").value("AT-01"))
                .andExpect(jsonPath("$.data.top_products[0].sold_quantity", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.featured_comments[0].author_name").value("Nguyễn Văn Dashboard"))
                .andExpect(jsonPath("$.data.recent_orders[0].order_code", notNullValue()))
                .andExpect(jsonPath("$.data.recent_posts[0].post_code").value("POST-DASH-01"));

        // Verify today & 30d & all ranges
        performGet("/api/v1/reports/dashboard?range=today", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chart_points", hasSize(6)));

        performGet("/api/v1/reports/dashboard?range=30d", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chart_points", hasSize(30)));

        performGet("/api/v1/reports/dashboard?range=all", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.range").value("all"));

        // Verify operational summary also reflects real counts and supports days filter
        performGet("/api/v1/reports/summary?days=30", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_draft_orders", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.confirmed_orders", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.pending_orders", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.total_revenue_vnd", greaterThanOrEqualTo(318000)))
                .andExpect(jsonPath("$.data.daily_series", hasSize(30)));
    }
}
