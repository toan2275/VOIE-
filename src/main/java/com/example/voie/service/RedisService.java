package com.example.voie.service;

import com.fasterxml.jackson.core.type.TypeReference;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public interface RedisService {

    void set(String key, Object value, long ttl, TimeUnit timeUnit);

    Object get(String key);

    <T> Optional<T> get(String key, Class<T> clazz);

    boolean exists(String key);

    void delete(String key);

    <T> Optional<T> getOptional(String key, TypeReference<T> type);

    void saveWithTTL(String key, Object value, long ttl, TimeUnit unit);

    Set<String> getAllKeys(String pattern);

    void delete(Collection<String> keys);
}
