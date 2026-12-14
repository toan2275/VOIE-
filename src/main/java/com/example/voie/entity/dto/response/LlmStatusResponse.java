package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class LlmStatusResponse {
    private boolean geminiConfigured;
    private boolean openaiConfigured;
    private boolean offlineFallbackAvailable;
    private String geminiModel;
    private String openaiModel;
    private Integer maxLlmInputChars;
    private Boolean cacheEnabled;
}
