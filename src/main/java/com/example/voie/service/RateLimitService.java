package com.example.voie.service;

import com.example.voie.entity.dto.RateLimitDTO;
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.utils.annotation.RateLimit;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.Refill;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Distributed token-bucket rate limiting service backed by Bucket4j + Redis (aligned with WH-BE).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimitService {

    private final ObjectProvider<ProxyManager<String>> proxyManagerProvider;

    @Value("${app.rate-limit.enabled:true}")
    private boolean rateLimitEnabled;

    public RateLimitDTO checkRateLimit(RateLimit rateLimitAnnotation,
                                       String identifier,
                                       String routeKey) {
        String key = buildKey(
                rateLimitAnnotation.type(),
                rateLimitAnnotation.key(),
                identifier,
                routeKey
        );

        int limit = rateLimitAnnotation.limit();
        int duration = rateLimitAnnotation.duration();
        boolean failClosed = rateLimitAnnotation.failClosed();
        long now = System.currentTimeMillis() / 1000;

        if (!rateLimitEnabled) {
            return new RateLimitDTO(true, limit, limit, now + duration, null);
        }

        ProxyManager<String> proxyManager = proxyManagerProvider.getIfAvailable();
        if (proxyManager == null) {
            return handleBackendUnavailable(key, limit, duration, failClosed, now, null);
        }

        try {
            Bandwidth bandwidth = Bandwidth.classic(
                    limit,
                    Refill.greedy(limit, Duration.ofSeconds(duration))
            );
            BucketConfiguration configuration = BucketConfiguration.builder()
                    .addLimit(bandwidth)
                    .build();

            Bucket bucket = proxyManager.builder().build(key, () -> configuration);
            ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);

            if (!probe.isConsumed()) {
                long waitSeconds = Math.max(1L, probe.getNanosToWaitForRefill() / 1_000_000_000L + 1L);
                long resetTime = now + waitSeconds;
                log.warn("Rate limit exceeded for key: {}", key);
                return new RateLimitDTO(false, 0, limit, resetTime, waitSeconds);
            }

            return new RateLimitDTO(
                    true,
                    (int) probe.getRemainingTokens(),
                    limit,
                    now + duration,
                    null
            );
        } catch (Exception e) {
            return handleBackendUnavailable(key, limit, duration, failClosed, now, e);
        }
    }

    private RateLimitDTO handleBackendUnavailable(String key,
                                                  int limit,
                                                  int duration,
                                                  boolean failClosed,
                                                  long now,
                                                  Exception e) {
        if (e != null) {
            log.error("Redis rate limit error for key: {}", key, e);
        } else {
            log.warn("Rate limit ProxyManager unavailable for key: {}", key);
        }

        if (failClosed) {
            return new RateLimitDTO(false, 0, limit, now + duration, (long) duration);
        }
        return new RateLimitDTO(true, limit, limit, now + duration, null);
    }

    private String buildKey(RateLimitType type,
                            String key,
                            String identifier,
                            String routeKey) {
        return String.format("rate_limit:%s:%s:%s:%s",
                type.name(),
                key,
                routeKey,
                identifier);
    }
}
