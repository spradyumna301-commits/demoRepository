package com.schwab.fde.transaction;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * FDE L2 Practical Assessment — Background Transaction Processing Service
 *
 * Key design decisions:
 * 1. Out-of-Order: Sequence-Based Processing (Option A)
 *    - Each account maintains a monotonic sequence counter.
 *    - Requests whose predecessors haven't been processed are held as PENDING_SEQUENCE.
 *    - After each successful processing, the service drains PENDING_SEQUENCE items in order.
 *
 * 2. Idempotency:
 *    - transactionId is the primary idempotency key stored in H2 (idempotency store).
 *    - requestId duplicate check prevents replay of the exact same HTTP request.
 *    - Business logic is applied only once; subsequent submissions return DUPLICATE.
 *
 * 3. Retry:
 *    - Transient failures set status to RETRY_PENDING with a retry counter.
 *    - RetryProcessor runs on a fixed schedule and re-drives them.
 *    - After maxRetryAttempts, status is set to FAILED permanently.
 *    - Idempotency check inside executeBusinessLogic ensures safe retries (no double-apply).
 *
 * 4. Separation of concerns (L2-FR-10):
 *    - Controller: input adapter.
 *    - ValidationService: business validation rules.
 *    - TransactionProcessingService: core lifecycle and state management.
 *    - RetryProcessor: retry scheduling.
 *    - TransientFailureSimulator: failure injection for testing.
 */
@SpringBootApplication
public class TransactionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TransactionServiceApplication.class, args);
    }
}
