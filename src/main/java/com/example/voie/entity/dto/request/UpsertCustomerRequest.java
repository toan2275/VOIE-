package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class UpsertCustomerRequest {
    private String fullName;
    @NotBlank
    private String phone;
    private String email;
    private String defaultAddress;
    private String tier = "STANDARD";
    private String note;
}
