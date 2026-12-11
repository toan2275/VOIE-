package com.example.voie.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class CatalogAndVariantIntegrationTests extends BaseIntegrationTest {

    @Test
    @DisplayName("GET /api/v1/catalog returns 7 categories, 20 SKUs, 13 colors (11+2), and 7 sizes (6+1)")
    void catalogOverviewMatchesSpecification() throws Exception {
        performGet("/api/v1/catalog")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.categories", hasSize(7)))
                .andExpect(jsonPath("$.data.products", hasSize(20)))
                .andExpect(jsonPath("$.data.colors", hasSize(13)))
                .andExpect(jsonPath("$.data.sizes", hasSize(7)))
                .andExpect(jsonPath("$.data.colors[?(@.ambiguous == false)]", hasSize(11)))
                .andExpect(jsonPath("$.data.colors[?(@.ambiguous == true)]", hasSize(2)))
                .andExpect(jsonPath("$.data.sizes[?(@.ambiguous == false)]", hasSize(6)))
                .andExpect(jsonPath("$.data.sizes[?(@.ambiguous == true)]", hasSize(1)));
    }

    @Test
    @DisplayName("GET /api/v1/catalog/products?keyword=ao phong finds AT-01..AT-04 regardless of accents")
    void searchProductsUnaccentedAliasMatchesShirtSkus() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/products")
                        .param("keyword", "ao phong")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.total_elements").value(4))
                .andExpect(jsonPath("$.data.content[*].sku", hasItem("AT-01")))
                .andExpect(jsonPath("$.data.content[*].sku", hasItem("AT-02")))
                .andExpect(jsonPath("$.data.content[*].sku", hasItem("AT-03")))
                .andExpect(jsonPath("$.data.content[*].sku", hasItem("AT-04")));
    }

    @Test
    @DisplayName("GET /api/v1/catalog/products/{sku} returns 404 with clear Vietnamese message when SKU missing")
    void getMissingProductReturnsClear404() throws Exception {
        performGet("/api/v1/catalog/products/AT-999")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error_code").value("PROD_001"))
                .andExpect(jsonPath("$.message", containsString("AT-999")));
    }

    @Test
    @DisplayName("RBAC: Staff is blocked (403) when saving products or variants; Admin succeeds (200)")
    void staffBlockedAndAdminSucceedsOnCatalogWrite() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        Map<String, Object> productBody = Map.of(
                "sku", "at-99",
                "category_id", "CAT-AT",
                "name", "Áo thun thử nghiệm",
                "aliases", List.of("áo thun test", "AO THUN TEST", "thun thử nghiệm")
        );

        performPost("/api/v1/catalog/products", productBody, staffToken)
                .andExpect(status().isForbidden());

        performPost("/api/v1/catalog/products", productBody, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saved.sku").value("AT-99"))
                .andExpect(jsonPath("$.data.saved.aliases", hasSize(2)));
    }

    @Test
    @DisplayName("Upsert product with invalid category returns 404 with clear Vietnamese message")
    void upsertProductInvalidCategoryReturnsClear404() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        Map<String, Object> body = Map.of(
                "sku", "AT-88",
                "category_id", "CAT-UNKNOWN",
                "name", "Áo test sai nhóm"
        );

        performPost("/api/v1/catalog/products", body, adminToken)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error_code").value("CAT_001"))
                .andExpect(jsonPath("$.message", containsString("CAT-UNKNOWN")));
    }

    @Test
    @DisplayName("Upsert ambiguous color without reason returns 400 with clear Vietnamese message")
    void upsertAmbiguousColorWithoutReasonReturnsClear400() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        Map<String, Object> body = Map.of(
                "code", "AMBIGUOUS_WARM",
                "name", "Mơ hồ (tông ấm)",
                "ambiguous", true
        );

        performPost("/api/v1/catalog/colors", body, adminToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("COL_001"))
                .andExpect(jsonPath("$.message", containsString("lý do mơ hồ")));
    }

    @Test
    @DisplayName("Variants: seeded variants exist, ambiguous color/size rejected with 400, duplicate combo rejected with 409")
    void variantBusinessRulesEnforcedWithClearErrors() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        // Seeded variants readable by staff
        performGet("/api/v1/catalog/variants/AT-01", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(5))));

        // Ambiguous color blocked with 400
        Map<String, Object> ambiguousColorReq = Map.of(
                "product_sku", "AT-01",
                "variant_sku", "AT-01-AMB-M",
                "color_code", "AMBIGUOUS_GREEN",
                "size_code", "M",
                "price_vnd", 159000,
                "stock_quantity", 10
        );
        performPost("/api/v1/catalog/variants", ambiguousColorReq, adminToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("VAR_003"))
                .andExpect(jsonPath("$.message", containsString("màu mơ hồ")));

        // Ambiguous size blocked with 400
        Map<String, Object> ambiguousSizeReq = Map.of(
                "product_sku", "AT-01",
                "variant_sku", "AT-01-BLACK-AMB",
                "color_code", "BLACK",
                "size_code", "AMBIGUOUS_SIZE",
                "price_vnd", 159000,
                "stock_quantity", 10
        );
        performPost("/api/v1/catalog/variants", ambiguousSizeReq, adminToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("VAR_003"))
                .andExpect(jsonPath("$.message", containsString("kích cỡ mơ hồ")));

        // Duplicate (product, color, size) under different variant_sku blocked with 409
        Map<String, Object> duplicateComboReq = Map.of(
                "product_sku", "AT-01",
                "variant_sku", "AT-01-BLACK-M-DUP",
                "color_code", "BLACK",
                "size_code", "M",
                "price_vnd", 159000,
                "stock_quantity", 10
        );
        performPost("/api/v1/catalog/variants", duplicateComboReq, adminToken)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error_code").value("VAR_002"))
                .andExpect(jsonPath("$.message", containsString("đã tồn tại")));

        // Valid new variant succeeds
        Map<String, Object> validNewReq = Map.of(
                "product_sku", "AT-01",
                "variant_sku", "AT-01-PINK-S",
                "color_code", "PINK",
                "size_code", "S",
                "price_vnd", 165000,
                "stock_quantity", 15
        );
        performPost("/api/v1/catalog/variants", validNewReq, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.variant_sku").value("AT-01-PINK-S"))
                .andExpect(jsonPath("$.data.price_vnd").value(165000))
                .andExpect(jsonPath("$.data.stock_quantity").value(15));
    }

    @Test
    @DisplayName("Delete rules: block deleting color attached to variants (400), allow soft-deleting product & deleting unused color/variant")
    void deleteCatalogAndVariantBusinessRules() throws Exception {
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        // Staff blocked with 403
        mockMvc.perform(delete("/api/v1/catalog/colors/BLACK")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        // Color used by seeded variants blocked with 400 (BR-1.3)
        mockMvc.perform(delete("/api/v1/catalog/colors/BLACK")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("COL_001"))
                .andExpect(jsonPath("$.message", containsString("đang có phân loại")));

        // Unused color can be deleted
        mockMvc.perform(delete("/api/v1/catalog/colors/YELLOW")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.colors", hasSize(12)));

        // Product soft-delete succeeds and can be re-activated via PATCH /status
        mockMvc.perform(delete("/api/v1/catalog/products/BL-02")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.products", hasSize(19)));

        performPatch("/api/v1/catalog/products/BL-02/status?active=true", null, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.products", hasSize(20)))
                .andExpect(jsonPath("$.data.saved.active").value(true));

        // Pause AK-02 and verify auto-generated SKU skips paused AK-02 and existing AK-03 -> AK-04
        performPatch("/api/v1/catalog/products/AK-02/status?active=false", null, adminToken)
                .andExpect(status().isOk());

        performGet("/api/v1/catalog/products/next-sku?categoryCode=CAT-AK", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("AK-04"));

        Map<String, Object> autoSkuProduct = Map.of(
                "category_id", "CAT-AK",
                "name", "Áo khoác gió tự sinh SKU"
        );
        performPost("/api/v1/catalog/products", autoSkuProduct, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.saved.sku").value("AK-04"));

        // Soft-delete seeded variant succeeds (status becomes inactive) and missing variant returns 404
        mockMvc.perform(delete("/api/v1/catalog/variants/70000000-0000-0000-0000-000000000023")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // Creating duplicate of a paused variant with create_only=true returns 409 VAR_004 instead of silently reactivating
        Map<String, Object> pausedDuplicateReq = Map.of(
                "product_sku", "BL-01",
                "variant_sku", "BL-01-WHITE-L",
                "color_code", "WHITE",
                "size_code", "L",
                "price_vnd", 125000,
                "stock_quantity", 40,
                "active", true,
                "create_only", true
        );
        performPost("/api/v1/catalog/variants", pausedDuplicateReq, adminToken)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error_code").value("VAR_004"));

        // Re-activating via PATCH /status succeeds
        performPatch("/api/v1/catalog/variants/70000000-0000-0000-0000-000000000023/status?active=true", null, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));

        // Creating duplicate of an active variant with create_only=true returns 409 VAR_002
        performPost("/api/v1/catalog/variants", pausedDuplicateReq, adminToken)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error_code").value("VAR_002"));

        mockMvc.perform(delete("/api/v1/catalog/variants/non-existent-id")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error_code").value("VAR_001"));
    }
}
