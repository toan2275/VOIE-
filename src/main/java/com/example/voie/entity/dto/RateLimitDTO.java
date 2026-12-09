package com.example.voie.entity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RateLimitDTO {
    private boolean allowed;
    private int remaining;
    private int limit;
    private long resetTime;
    private Long retryAfter;
}
