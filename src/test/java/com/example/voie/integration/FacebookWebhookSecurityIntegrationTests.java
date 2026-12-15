package com.example.voie.integration;

import com.example.voie.entity.SalePost;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.SalePostRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@TestPropertySource(properties = {
        "app.facebook.app-secret=test_fb_app_secret_2026"
})
class FacebookWebhookSecurityIntegrationTests extends BaseIntegrationTest {

    private static final String APP_SECRET = "test_fb_app_secret_2026";

    @Autowired
    private SalePostRepository salePostRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    @DisplayName("BR-10.2: Reject missing or invalid X-Hub-Signature-256 with 401 FB_001 and accept valid HMAC-SHA256")
    void enforcesHmacSha256SignatureWhenSecretConfigured() throws Exception {
        salePostRepository.save(SalePost.builder()
                .postCode("POST-SEC-01")
                .externalPostId("fb_post_security_01")
                .platform(PostPlatform.FACEBOOK)
                .product(productRepository.findBySkuWithCategory("AT-01").orElse(null))
                .title("Áo thun Security Test")
                .content("Áo thun 159k")
                .priceVnd(159000)
                .status(PostStatus.PUBLISHED)
                .build());

        String payload = """
                {
                  "object": "page",
                  "entry": [
                    {
                      "id": "page_sec_1",
                      "changes": [
                        {
                          "field": "feed",
                          "value": {
                            "item": "comment",
                            "verb": "add",
                            "comment_id": "fb_hmac_cmt_01",
                            "post_id": "fb_post_security_01",
                            "parent_id": "fb_post_security_01",
                            "message": "Giá bao nhiêu shop ơi?",
                            "from": { "id": "user_sec_1", "name": "Hải Yến" }
                          }
                        }
                      ]
                    }
                  ]
                }
                """;

        // 1. Missing X-Hub-Signature-256 -> 401 FB_001
        mockMvc.perform(post("/api/v1/webhooks/facebook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error_code").value("FB_001"));

        // 2. Wrong signature -> 401 FB_001
        mockMvc.perform(post("/api/v1/webhooks/facebook")
                        .header("X-Hub-Signature-256", "sha256=0000000000000000000000000000000000000000000000000000000000000000")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error_code").value("FB_001"));

        // 3. Valid HMAC-SHA256 signature -> 200 EVENT_RECEIVED
        String validSignature = "sha256=" + computeHmacSha256Hex(APP_SECRET, payload);
        mockMvc.perform(post("/api/v1/webhooks/facebook")
                        .header("X-Hub-Signature-256", validSignature)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("EVENT_RECEIVED"))
                .andExpect(jsonPath("$.data.processed_comments").value(1))
                .andExpect(jsonPath("$.data.comments[0].intent").value("PRODUCT_INQUIRY"));
    }

    private static String computeHmacSha256Hex(String secret, String rawBody) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] bytes = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
