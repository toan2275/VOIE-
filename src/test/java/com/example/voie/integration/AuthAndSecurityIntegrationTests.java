package com.example.voie.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class AuthAndSecurityIntegrationTests extends BaseIntegrationTest {

    @Test
    void should_RejectUnauthenticatedRequestWith401_When_TokenMissing() throws Exception {
        performGet("/api/v1/orders")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error_code").value("AUTH_401"));
    }

    @Test
    void should_RegisterLoginRefreshAndChangePassword_When_ValidCredentials() throws Exception {
        String registerPayload = """
                {
                  "username": "operator_test_01",
                  "password": "Password@123",
                  "confirm_password": "Password@123",
                  "full_name": "Nguyen Van A",
                  "email": "operator01@voie.local"
                }
                """;

        MvcResult regResult = performPost("/api/v1/auth/register", registerPayload, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.username").value("operator_test_01"))
                .andExpect(jsonPath("$.data.token_type").value("Bearer"))
                .andExpect(jsonPath("$.data.access_token").isNotEmpty())
                .andExpect(jsonPath("$.data.refresh_token").isNotEmpty())
                .andReturn();

        performPost("/api/v1/auth/register", registerPayload, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error_code").value("AUTH_002"));

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String refreshToken = regJson.path("data").path("refresh_token").asText();
        String accessToken = regJson.path("data").path("access_token").asText();

        // Refresh token MUST NOT be accepted as an access token for protected endpoints
        performGet("/api/v1/orders", refreshToken)
                .andExpect(status().isUnauthorized());

        // Exchange refresh token for a fresh access token
        String refreshPayload = """
                {
                  "refresh_token": "%s"
                }
                """.formatted(refreshToken);

        performPost("/api/v1/auth/refresh-token", refreshPayload, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.access_token").isNotEmpty());

        // Change password
        String changePwdPayload = """
                {
                  "old_password": "Password@123",
                  "new_password": "NewPassword@456"
                }
                """;
        performPost("/api/v1/auth/change-password", changePwdPayload, accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void should_EnforceRbacPermissions_When_StaffAndAdminAccessEndpoints() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");
        String adminToken = loginAndGetAccessToken("admin", "Admin@123");

        performGet("/api/v1/auth/my-permissions", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.permissions", hasItem("PERM_ORDER_EXTRACT")))
                .andExpect(jsonPath("$.data.permissions", not(hasItem("PERM_CATALOG_UPDATE"))));

        performPost("/api/v1/auth/check-permission",
                """
                { "resource": "ORDER", "action": "CREATE" }
                """,
                staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.allowed").value(true));

        String newProduct = """
                {
                  "sku": "AT-99",
                  "category_id": "CAT-AT",
                  "name": "Áo thun thử nghiệm",
                  "aliases": ["áo thun thử nghiệm"]
                }
                """;

        // Staff lacks PERM_CATALOG_UPDATE -> 403 Forbidden
        performPost("/api/v1/catalog/products", newProduct, staffToken)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error_code").value("AUTH_003"));

        // Admin has PERM_CATALOG_UPDATE -> 200 OK
        performPost("/api/v1/catalog/products", newProduct, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saved.sku").value("AT-99"));
    }

    @Test
    void should_MaskPasswordInValidationErrors_When_LoginInvalid() throws Exception {
        String invalidLogin = """
                {
                  "username": "ab",
                  "password": "123"
                }
                """;
        performPost("/api/v1/auth/login", invalidLogin, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error_code").value("COM_001"))
                .andExpect(jsonPath("$.field_errors[?(@.field=='password')].rejected_value", hasItem(nullValue())));
    }

    @Test
    void should_LogoutSuccessfully_When_Authenticated() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        performPost("/api/v1/auth/logout", "{}", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void should_ReadAndUpdateOwnProfile_When_Authenticated() throws Exception {
        String staffToken = loginAndGetAccessToken("staff", "Staff@123");

        performGet("/api/v1/users/me", staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("staff"))
                .andExpect(jsonPath("$.data.roles").isArray());

        String updatePayload = """
                {
                  "first_name": "Nhân Viên",
                  "last_name": "Chốt Đơn",
                  "email": "staff.profile.updated@voie.local",
                  "phone_number": "0912345678",
                  "address": "123 Cầu Giấy, Hà Nội"
                }
                """;

        performPut("/api/v1/users/me", updatePayload, staffToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.first_name").value("Nhân Viên"))
                .andExpect(jsonPath("$.data.last_name").value("Chốt Đơn"))
                .andExpect(jsonPath("$.data.email").value("staff.profile.updated@voie.local"))
                .andExpect(jsonPath("$.data.phone_number").value("0912345678"));

        String invalidEmailPayload = """
                {
                  "email": "not-an-email"
                }
                """;
        performPut("/api/v1/users/me", invalidEmailPayload, staffToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("COM_001"));
    }
}
