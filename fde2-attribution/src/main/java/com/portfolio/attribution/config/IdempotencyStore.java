package com.portfolio.attribution.config;

import com.portfolio.attribution.model.response.AttributionResponse;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory idempotency store.
 * Rule 14: The same requestId must not create duplicate processing results in the same run context.
 * Production note: Replace with Redis or a distributed cache for multi-node deployments.
 */
@Component
public class IdempotencyStore {

    private final Map<String, AttributionResponse> cache = new ConcurrentHashMap<>();

    public boolean contains(String requestId) {
        return cache.containsKey(requestId);
    }

    public AttributionResponse get(String requestId) {
        return cache.get(requestId);
    }

    public void put(String requestId, AttributionResponse response) {
        cache.put(requestId, response);
    }
}
