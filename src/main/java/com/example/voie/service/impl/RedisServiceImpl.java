package com.example.voie.service.impl;

import com.example.voie.service.RedisService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisServiceImpl implements RedisService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void set(String key, Object value, long ttl, TimeUnit timeUnit) {
        redisTemplate.opsForValue().set(key, value, ttl, timeUnit);
    }

    @Override
    public Object get(String key) {
        return redisTemplate.opsForValue().get(key);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Optional<T> get(String key, Class<T> clazz) {
        try {
            Object value = redisTemplate.opsForValue().get(key);
            if (value == null) {
                return Optional.empty();
            }
            if (clazz.isInstance(value)) {
                return Optional.of((T) value);
            }
            if (value instanceof String json && !clazz.equals(String.class)) {
                return Optional.of(objectMapper.readValue(json, clazz));
            }
            return Optional.of(objectMapper.convertValue(value, clazz));
        } catch (Exception e) {
            log.error("Error converting Redis key {} to {}: {}", key, clazz.getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public boolean exists(String key) {
        try {
            Boolean exists = redisTemplate.hasKey(key);
            return Boolean.TRUE.equals(exists);
        } catch (Exception e) {
            log.error("Error checking Redis key {}: {}", key, e.getMessage());
            return false;
        }
    }

    @Override
    public void delete(String key) {
        redisTemplate.delete(key);
    }

    @Override
    public <T> Optional<T> getOptional(String key, TypeReference<T> type) {
        try {
            Object value = redisTemplate.opsForValue().get(key);
            if (value == null) {
                return Optional.empty();
            }
            T result = value instanceof String json
                    ? objectMapper.readValue(json, type)
                    : objectMapper.convertValue(value, type);
            return Optional.ofNullable(result);
        } catch (Exception e) {
            log.debug("Cache read/deserialize miss for key {}: {}", key, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void saveWithTTL(String key, Object value, long ttl, TimeUnit unit) {
        if (key == null || value == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue().set(key, json, ttl, unit);
        } catch (Exception e) {
            log.debug("Failed to save Redis key {}: {}", key, e.getMessage());
        }
    }

    @Override
    public Set<String> getAllKeys(String pattern) {
        if (pattern == null || pattern.isBlank()) {
            return Collections.emptySet();
        }
        try {
            Set<String> keys = redisTemplate.keys(pattern);
            return keys != null ? keys : Collections.emptySet();
        } catch (Exception e) {
            log.error("Error listing Redis keys for pattern {}: {}", pattern, e.getMessage());
            return Collections.emptySet();
        }
    }

    @Override
    public void delete(Collection<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return;
        }
        try {
            redisTemplate.delete(keys);
        } catch (Exception e) {
            log.error("Error deleting Redis keys: {}", e.getMessage());
        }
    }
}
