package com.schwab.fde.transaction.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled component that polls for RETRY_PENDING transactions and re-drives them.
 * Implements retry-safe behavior (L2-FR-09): idempotency is re-checked inside
 * executeBusinessLogic so there is no duplicate side-effect risk on retry.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RetryProcessor {

    private final TransactionProcessingService processingService;

    /**
     * Runs every 10 seconds to pick up RETRY_PENDING transactions.
     * In production, this would be a backoff-aware scheduler or queue consumer.
     */
    @Scheduled(fixedDelayString = "${transaction.retry.delay-ms:10000}")
    public void runRetry() {
        log.info("[RETRY-SCHEDULER] Checking for RETRY_PENDING transactions...");
        processingService.retryPending();
    }
}
