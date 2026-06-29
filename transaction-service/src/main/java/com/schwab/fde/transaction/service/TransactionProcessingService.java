package com.schwab.fde.transaction.service;

import com.schwab.fde.transaction.model.*;
import com.schwab.fde.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Core business processing service (L2-FR-03 through L2-FR-12).
 *
 * Design choices:
 * - Out-of-order strategy: Sequence-Based Processing (Option A from spec).
 *   Each account has a monotonic sequence counter. Requests whose prior
 *   sequences are not yet processed are marked PENDING_SEQUENCE.
 *   When sequence N is processed, PENDING_SEQUENCE items for the same account
 *   are drained in order.
 *
 * - Idempotency: transactionId is the idempotency key stored in the DB.
 *   Re-submission of same transactionId returns DUPLICATE immediately
 *   without re-executing business logic (L2-FR-05, L2-FR-06).
 *
 * - Retry: On transient failure, status is set to RETRY_PENDING.
 *   RetryProcessor polls and re-drives these up to max-attempts.
 *   Because we check idempotency before applying business logic, a retry
 *   that somehow triggers a second DB record is prevented (L2-FR-09).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionProcessingService {

    private final TransactionRepository repository;
    private final ValidationService validationService;
    private final TransientFailureSimulator failureSimulator;

    @Value("${transaction.retry.max-attempts:3}")
    private int maxRetryAttempts;

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    /**
     * Ingest and process a single transaction request.
     * Returns the persisted entity (caller can inspect status).
     */
    @Transactional
    public TransactionRequest process(TransactionRequestDto dto) {
        log.info("[INGEST] transactionId={} requestId={} seq={} account={}",
                dto.getTransactionId(), dto.getRequestId(), dto.getSequence(), dto.getAccountId());

        // --- Step 1: Duplicate request check (same requestId re-submitted) ---
        Optional<TransactionRequest> byRequestId = repository.findByRequestId(dto.getRequestId());
        if (byRequestId.isPresent()) {
            log.warn("[DUPLICATE-REQUEST] requestId={} already exists with status={}",
                    dto.getRequestId(), byRequestId.get().getStatus());
            return byRequestId.get(); // idempotent no-op
        }

        // --- Step 2: Build initial entity in RECEIVED state ---
        TransactionRequest txn = TransactionRequest.builder()
                .transactionId(dto.getTransactionId())
                .requestId(dto.getRequestId())
                .sequence(dto.getSequence())
                .accountId(dto.getAccountId())
                .type(dto.getType())
                .amount(dto.getAmount())
                .status(TransactionStatus.RECEIVED)
                .receivedAt(LocalDateTime.now())
                .build();
        txn = repository.save(txn);

        // --- Step 3: Business validation (L2-FR-02) ---
        String validationError = validationService.validate(dto);
        if (validationError != null) {
            return markFailed(txn, "Validation failed: " + validationError);
        }

        // --- Step 4: Idempotency check on transactionId (different requestId same txn) ---
        Optional<TransactionRequest> existing = repository
                .findByTransactionId(dto.getTransactionId());
        // existing will include txn itself; look for one that is already PROCESSED
        boolean alreadyProcessed = existing.stream()
                .anyMatch(e -> !e.getId().equals(txn.getId())
                        && e.getStatus() == TransactionStatus.PROCESSED);
        if (alreadyProcessed) {
            log.warn("[DUPLICATE-TXN] transactionId={} already PROCESSED", dto.getTransactionId());
            return markDuplicate(txn);
        }

        // --- Step 5: Out-of-order / sequence check (Option A) ---
        if (!isSequenceReady(dto.getAccountId(), dto.getSequence())) {
            log.warn("[OUT-OF-ORDER] transactionId={} seq={} pending prior sequence",
                    dto.getTransactionId(), dto.getSequence());
            txn.setStatus(TransactionStatus.PENDING_SEQUENCE);
            txn.setUpdatedAt(LocalDateTime.now());
            return repository.save(txn);
        }

        // --- Step 6: Execute business logic ---
        return executeBusinessLogic(txn);
    }

    /**
     * Batch ingest: process a list of requests and return summary (L2-FR-11).
     */
    @Transactional
    public ProcessingSummary processBatch(List<TransactionRequestDto> dtos) {
        log.info("[BATCH] Processing {} transactions", dtos.size());
        dtos.forEach(this::process);
        return buildSummary();
    }

    /**
     * Retry all RETRY_PENDING transactions (called by RetryProcessor scheduler).
     */
    @Transactional
    public void retryPending() {
        List<TransactionRequest> pending =
                repository.findByStatus(TransactionStatus.RETRY_PENDING);
        log.info("[RETRY] Found {} transactions in RETRY_PENDING", pending.size());

        for (TransactionRequest txn : pending) {
            if (txn.getRetryCount() >= maxRetryAttempts) {
                log.error("[RETRY-EXHAUSTED] transactionId={} after {} attempts",
                        txn.getTransactionId(), txn.getRetryCount());
                markFailed(txn, "Max retry attempts (" + maxRetryAttempts + ") exhausted");
                continue;
            }
            log.info("[RETRY-ATTEMPT] transactionId={} attempt={}",
                    txn.getTransactionId(), txn.getRetryCount() + 1);
            executeBusinessLogic(txn);
        }
    }

    /**
     * After a sequence is processed, drain any PENDING_SEQUENCE items for that account
     * whose prior sequences are now satisfied.
     */
    @Transactional
    public void drainPendingSequences(String accountId) {
        List<TransactionRequest> pending = repository
                .findByAccountIdAndStatusOrderBySequenceAsc(
                        accountId, TransactionStatus.PENDING_SEQUENCE);

        for (TransactionRequest txn : pending) {
            if (isSequenceReady(accountId, txn.getSequence())) {
                log.info("[DRAIN] transactionId={} seq={} now ready",
                        txn.getTransactionId(), txn.getSequence());
                executeBusinessLogic(txn);
            } else {
                break; // gap still exists; stop processing
            }
        }
    }

    /**
     * Build a processing summary across all records (L2-FR-11).
     */
    public ProcessingSummary buildSummary() {
        List<Object[]> rows = repository.countGroupByStatus();
        Map<String, Long> breakdown = rows.stream()
                .collect(Collectors.toMap(
                        r -> ((TransactionStatus) r[0]).name(),
                        r -> (Long) r[1]));

        long total = breakdown.values().stream().mapToLong(Long::longValue).sum();

        return ProcessingSummary.builder()
                .total((int) total)
                .processed(breakdown.getOrDefault("PROCESSED", 0L).intValue())
                .duplicate(breakdown.getOrDefault("DUPLICATE", 0L).intValue())
                .failed(breakdown.getOrDefault("FAILED", 0L).intValue())
                .retryPending(breakdown.getOrDefault("RETRY_PENDING", 0L).intValue())
                .pendingSequence(breakdown.getOrDefault("PENDING_SEQUENCE", 0L).intValue())
                .statusBreakdown(breakdown)
                .build();
    }

    // -----------------------------------------------------------------------
    // Internal helpers
    // -----------------------------------------------------------------------

    /**
     * Sequence-based ordering check (L2-FR-07, Option A):
     * Sequence 1 is always ready (baseline). For N > 1, sequence N-1 must
     * already be in PROCESSED state for the same account.
     */
    private boolean isSequenceReady(String accountId, int sequence) {
        if (sequence == 1) return true;
        Optional<Integer> maxProcessed =
                repository.findMaxProcessedSequenceByAccount(accountId);
        return maxProcessed.isPresent() && maxProcessed.get() >= sequence - 1;
    }

    /**
     * Apply the actual business logic (debit/credit).
     * Separated from input handling (L2-FR-10).
     */
    private TransactionRequest executeBusinessLogic(TransactionRequest txn) {
        txn.setStatus(TransactionStatus.PROCESSING);
        txn.setUpdatedAt(LocalDateTime.now());
        txn = repository.save(txn);

        // Simulate transient failure (L2-FR-08)
        if (failureSimulator.shouldFailTransiently(txn.getTransactionId())) {
            log.warn("[TRANSIENT-FAILURE] transactionId={} will retry", txn.getTransactionId());
            txn.setStatus(TransactionStatus.RETRY_PENDING);
            txn.setRetryCount(txn.getRetryCount() + 1);
            txn.setFailureReason("Transient failure simulated");
            txn.setUpdatedAt(LocalDateTime.now());
            return repository.save(txn);
        }

        // Apply business rule: log the debit/credit (in prod: update ledger)
        log.info("[PROCESSING] {} {} {} on account {}",
                txn.getType(), txn.getAmount(), txn.getTransactionId(), txn.getAccountId());

        txn.setStatus(TransactionStatus.PROCESSED);
        txn.setProcessedAt(LocalDateTime.now());
        txn.setUpdatedAt(LocalDateTime.now());
        txn = repository.save(txn);

        // After processing, drain any pending-sequence items for this account
        drainPendingSequences(txn.getAccountId());

        return txn;
    }

    private TransactionRequest markFailed(TransactionRequest txn, String reason) {
        log.error("[FAILED] transactionId={} reason={}", txn.getTransactionId(), reason);
        txn.setStatus(TransactionStatus.FAILED);
        txn.setFailureReason(reason);
        txn.setUpdatedAt(LocalDateTime.now());
        return repository.save(txn);
    }

    private TransactionRequest markDuplicate(TransactionRequest txn) {
        txn.setStatus(TransactionStatus.DUPLICATE);
        txn.setFailureReason("Duplicate transactionId — already processed");
        txn.setUpdatedAt(LocalDateTime.now());
        return repository.save(txn);
    }
}
