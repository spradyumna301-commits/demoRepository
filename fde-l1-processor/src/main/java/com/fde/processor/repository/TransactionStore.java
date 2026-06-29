package com.fde.processor.repository;

import com.fde.processor.model.entity.TransactionRecord;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory transaction state store and deduplication registry.
 *
 * Design note (6.1 Idempotency):
 * - processedTransactionIds tracks all successfully processed transactionIds.
 * - processedRequestIds tracks all requestIds/idempotencyKeys seen.
 * - ConcurrentHashMap ensures thread-safety for concurrent batch submissions.
 * - Production replacement: Redis or a persistent DB with unique constraint on transactionId.
 */
@Repository
public class TransactionStore {

    // Key: transactionId → full record (for state tracking and result retrieval)
    private final Map<String, TransactionRecord> store = new ConcurrentHashMap<>();

    // Secondary deduplication index by requestId / idempotencyKey
    private final Set<String> processedRequestIds = ConcurrentHashMap.newKeySet();

    public boolean isTransactionDuplicate(String transactionId) {
        TransactionRecord r = store.get(transactionId);
        return r != null && "PROCESSED".equals(r.getStatus());
    }

    public boolean isRequestDuplicate(String requestId) {
        return requestId != null && processedRequestIds.contains(requestId);
    }

    public void save(TransactionRecord record) {
        store.put(record.getTransactionId(), record);
    }

    public void markRequestProcessed(String requestId) {
        if (requestId != null) {
            processedRequestIds.add(requestId);
        }
    }

    public Optional<TransactionRecord> findByTransactionId(String transactionId) {
        return Optional.ofNullable(store.get(transactionId));
    }

    public Collection<TransactionRecord> findAll() {
        return store.values();
    }

    public int countByStatus(String status) {
        return (int) store.values().stream()
                .filter(r -> status.equals(r.getStatus()))
                .count();
    }

    // For test isolation — clear state between test runs
    public void clear() {
        store.clear();
        processedRequestIds.clear();
    }
}
