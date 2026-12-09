package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Response trả về khi rate limit bị vượt quá (aligned with WH-BE).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class RateLimitErrorResponse extends BaseResponse<Object> {

    private Long retryAfter;
    private Integer limit;
    private Integer remaining;
    private Long resetTime;

    public RateLimitErrorResponse(String code, String message, Long retryAfter,
                                  Integer limit, Integer remaining, Long resetTime) {
        super(false, code, message, null, null, LocalDateTime.now());
        this.retryAfter = retryAfter;
        this.limit = limit;
        this.remaining = remaining;
        this.resetTime = resetTime;
    }
}
