package com.example.voie.security;

import com.example.voie.service.RedisService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JwtAuthFilterTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void should_RejectToken_When_TokenIsBlacklistedInRedis() throws Exception {
        JwtProvider jwtProvider = mock(JwtProvider.class);
        CustomUserDetailsService userDetailsService = mock(CustomUserDetailsService.class);
        RedisService redisService = mock(RedisService.class);

        when(jwtProvider.validateToken("revoked-jwt")).thenReturn(true);
        when(jwtProvider.getTokenFingerprint("revoked-jwt")).thenReturn("fp-123");
        when(redisService.exists("jwt:blacklist:fp-123")).thenReturn(true);

        JwtAuthFilter filter = new JwtAuthFilter(jwtProvider, userDetailsService, redisService);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/orders");
        request.addHeader("Authorization", "Bearer revoked-jwt");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(userDetailsService);
        verify(chain).doFilter(request, response);
    }
}
