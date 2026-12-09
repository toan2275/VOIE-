package com.example.voie.utils.annotation;

import com.example.voie.entity.enums.RateLimitType;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Custom annotation để áp dụng rate limiting phân tán cho API endpoints (aligned with WH-BE).
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    String key();

    int limit() default 100;

    int duration() default 60;

    RateLimitType type() default RateLimitType.IP;

    String message() default "Bạn thao tác quá nhanh, vui lòng thử lại sau.";

    boolean failClosed() default false;
}
