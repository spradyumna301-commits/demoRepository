package com.schwab.fde.transaction.service;

import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Simulates transient failures for specific transaction IDs (L2-FR-08).
 * In production this would be replaced by actual downstream call failures.
 *
 * Design note: we track which IDs have already failed once so retry succeeds,
 * demonstrating no duplicate side-effect on retry (L2-FR-09).
 */
@Component
public class TransientFailureSimulator {

    /** TXN IDs that should fail on first attempt (simulate transient error). */
    private static final Set<String> TRANSIENT_FAILURE_IDS = Set.of("TXN-2005");

    /** Track IDs that already experienced one transient failure. */
    private final Set<String> alreadyFailedOnce = new java.util.concurrent.ConcurrentHashMap<String, Boolean>().newKeySet();

    /**
     * Returns true if this transaction should fail transiently on this attempt.
     * On the second attempt, it returns false (simulating recovery).
     */
    public boolean shouldFailTransiently(String transactionId) {
        if (TRANSIENT_FAILURE_IDS.contains(transactionId)) {
            if (!alreadyFailedOnce.contains(transactionId)) {
                alreadyFailedOnce.add(transactionId);
                return true; // first attempt -> simulate failure
            }
        }
        return false; // subsequent attempt or non-targeted ID -> succeed
    }

    /** Reset state (for testing). */
    public void reset() {
        alreadyFailedOnce.clear();
    }
}
