package com.lac.chatbot.service;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory TTL cache for frequently asked retrieval queries and FAQ responses.
 * Automatically invalidated whenever documents or FAQs are modified.
 */
@Service
public class QueryCacheService {

    public record CachedEntry<T>(T value, Instant expiresAt) {}

    private static final long TTL_SECONDS = 300;
    private static final int MAX_ENTRIES = 250;
    private final Map<String, CachedEntry<Object>> cache = new ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    public <T> Optional<T> get(String key, Class<T> type) {
        CachedEntry<Object> entry = cache.get(key);
        if (entry == null) return Optional.empty();
        if (Instant.now().isAfter(entry.expiresAt())) {
            cache.remove(key);
            return Optional.empty();
        }
        if (type.isInstance(entry.value())) {
            return Optional.of((T) entry.value());
        }
        return Optional.empty();
    }

    public void put(String key, Object value) {
        if (cache.size() >= MAX_ENTRIES) {
            cache.clear();
        }
        cache.put(key, new CachedEntry<>(value, Instant.now().plusSeconds(TTL_SECONDS)));
    }

    public void invalidateAll() {
        cache.clear();
    }
}
