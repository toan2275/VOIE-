package com.example.voie.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class RateLimitExceededException extends BaseException {

    private final Long retryAfter;

    public RateLimitExceededException(String message, Long retryAfter) {
        super(ErrorCode.RATE_LIMIT_EXCEEDED.getCode(), message, HttpStatus.TOO_MANY_REQUESTS);
        this.retryAfter = retryAfter;
    }

    public RateLimitExceededException(Long retryAfter) {
        super(ErrorCode.RATE_LIMIT_EXCEEDED, HttpStatus.TOO_MANY_REQUESTS);
        this.retryAfter = retryAfter;
    }
}
