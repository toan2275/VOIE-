package com.example.voie;

import com.example.voie.integration.BaseIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VoieApplicationTests extends BaseIntegrationTest {

    @Test
    void contextLoadsAndHealthEndpointIsUp() throws Exception {
        performGet("/api/v1/health")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("UP"));
    }
}
