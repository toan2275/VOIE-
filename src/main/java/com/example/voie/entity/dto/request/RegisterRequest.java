package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class RegisterRequest {

    @NotBlank(message = "Username must not be blank")
    @Size(min = 3, max = 50)
    private String username;

    @NotBlank(message = "Password must not be blank")
    @Size(min = 6, max = 100)
    private String password;

    @Size(min = 6, max = 100)
    private String confirmPassword;

    @Size(max = 100)
    private String fullName;

    @Email
    @Size(max = 100)
    private String email;

    @Size(max = 15)
    private String phoneNumber;
}
