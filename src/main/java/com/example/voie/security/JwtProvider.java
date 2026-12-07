package com.example.voie.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.example.voie.entity.Account;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class JwtProvider {

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.access-token-expiration:3600s}")
    private Duration accessExpiration;

    @Value("${app.jwt.refresh-token-expiration:86400s}")
    private Duration refreshExpiration;

    @Value("${app.jwt.issuer:voie-api}")
    private String issuer;

    @PostConstruct
    public void init() {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(secret);
            if (keyBytes.length < 64) {
                throw new IllegalArgumentException(
                        "JWT secret key must be at least 512 bits (64 bytes) for HS512 algorithm. "
                                + "Current size: " + (keyBytes.length * 8) + " bits");
            }
            log.info("JWT configuration validated successfully (issuer={}, accessExp={}, refreshExp={})",
                    issuer, accessExpiration, refreshExpiration);
        } catch (IllegalArgumentException e) {
            log.error("Invalid JWT secret key configuration: {}", e.getMessage());
            throw new IllegalStateException(
                    "JWT secret key configuration is invalid. Please check application.yml", e);
        }
    }

    public String buildAccessToken(Account account, List<String> roles) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("roles", roles);
        claims.put("userId", account.getId());
        claims.put("type", "accessToken");
        return buildToken(claims, account.getUsername(), accessExpiration);
    }

    public String buildRefreshToken(Account account) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", account.getId());
        claims.put("type", "refreshToken");
        return buildToken(claims, account.getUsername(), refreshExpiration);
    }

    public String getExpirationAccessToken(String token) {
        Claims claims = getClaimsFromToken(token);
        return String.valueOf(claims.getExpiration().getTime());
    }

    public String getExpirationRefreshToken(String token) {
        Claims claims = getClaimsFromToken(token);
        return String.valueOf(claims.getExpiration().getTime());
    }

    public long getRemainingTtlSeconds(String token) {
        try {
            Claims claims = getClaimsFromToken(token);
            long diffMillis = claims.getExpiration().getTime() - System.currentTimeMillis();
            return diffMillis > 0 ? Math.max(1L, diffMillis / 1000L) : 0L;
        } catch (Exception e) {
            return 0L;
        }
    }

    public String getTokenFingerprint(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    private String buildToken(Map<String, Object> claims, String username, Duration expiration) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expiration.toMillis());
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(expiry)
                .setIssuer(issuer)
                .signWith(getSigningKey(), SignatureAlgorithm.HS512)
                .compact();
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token);
            return true;
        } catch (MalformedJwtException e) {
            log.error("Invalid token: {}", e.getMessage());
            return false;
        } catch (ExpiredJwtException e) {
            log.error("Token has expired: {}", e.getMessage());
            return false;
        } catch (UnsupportedJwtException e) {
            log.error("Tokens are not supported: {}", e.getMessage());
            return false;
        } catch (IllegalArgumentException e) {
            log.error("Empty token: {}", e.getMessage());
            return false;
        } catch (SignatureException e) {
            log.error("Invalid token signature: {}", e.getMessage());
            return false;
        }
    }

    public String getUsernameFromToken(String token) {
        return getClaimsFromToken(token).getSubject();
    }

    public String getUserIdFromToken(String token) {
        return getClaimsFromToken(token).get("userId", String.class);
    }

    public String getTypeFromToken(String token) {
        return getClaimsFromToken(token).get("type", String.class);
    }

    @SuppressWarnings("unchecked")
    public List<String> getRolesFromToken(String token) {
        return (List<String>) getClaimsFromToken(token).get("roles");
    }

    public boolean isRefreshToken(String token) {
        try {
            return "refreshToken".equals(getTypeFromToken(token));
        } catch (Exception e) {
            return false;
        }
    }

    private Claims getClaimsFromToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private SecretKey getSigningKey() {
        byte[] keyBytes = Base64.getDecoder().decode(secret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
