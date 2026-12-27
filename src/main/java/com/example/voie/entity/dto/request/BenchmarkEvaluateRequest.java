package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class BenchmarkEvaluateRequest {

    @Size(max = 50)
    private String phenomenon;

    @Size(max = 4000)
    private String customText;

    private Boolean useLlm = false;
}
