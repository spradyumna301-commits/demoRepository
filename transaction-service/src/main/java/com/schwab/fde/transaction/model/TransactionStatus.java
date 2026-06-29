package com.schwab.fde.transaction.model;

/**
 * Lifecycle states for a transaction request.
 *
 * RECEIVED        -> Initial state when request is ingested.
 * PROCESSING      -> Business logic is being applied.
 * PROCESSED       -> Successfully completed.
 * DUPLICATE       -> Already processed with same transactionId (idempotency guard).
 * FAILED          -> Validation failed or retry exhausted.
 * RETRY_PENDING   -> Transient failure occurred; scheduled for retry.
 * PENDING_SEQUENCE-> Out-of-order: waiting for prior sequence numbers.
 */
public enum TransactionStatus {
    RECEIVED,
    PROCESSING,
    PROCESSED,
    DUPLICATE,
    FAILED,
    RETRY_PENDING,
    PENDING_SEQUENCE
}
