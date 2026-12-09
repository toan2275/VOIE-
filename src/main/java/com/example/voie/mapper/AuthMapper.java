package com.example.voie.mapper;

import com.example.voie.entity.Account;
import com.example.voie.entity.dto.request.RegisterRequest;
import com.example.voie.entity.dto.response.AuthResponse;
import com.example.voie.entity.dto.response.RefreshTokenResponse;
import com.example.voie.entity.enums.AccountStatus;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Mapper for authentication entities and response DTOs (aligned with WH-BE).
 */
@Component
public class AuthMapper {

    public AuthResponse toResponse(String accessToken,
                                   String refreshToken,
                                   String expireAccessToken,
                                   String expireRefreshToken,
                                   String ip,
                                   String username,
                                   List<String> roles) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expireAccessToken(expireAccessToken)
                .expireRefreshToken(expireRefreshToken)
                .ip(ip)
                .username(username)
                .roles(roles)
                .build();
    }

    public RefreshTokenResponse toRefreshResponse(String accessToken, String expireAccessToken) {
        return RefreshTokenResponse.builder()
                .accessToken(accessToken)
                .expireAccessToken(expireAccessToken)
                .build();
    }

    public Account toAccount(RegisterRequest request, String encodedPassword) {
        return Account.builder()
                .username(request.getUsername().trim())
                .password(encodedPassword)
                .status(AccountStatus.ACTIVE)
                .build();
    }
}
