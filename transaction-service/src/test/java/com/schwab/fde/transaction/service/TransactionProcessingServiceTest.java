package com.schwab.fde.transaction.service;

import com.schwab.fde.transaction.model.*;
import com.schwab.fde.transaction.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration-style unit tests covering all L2-FR-12 scenarios:
 * duplicate, out-of-order, invalid, and retry.
 */
@SpringBootTest
@Transactional
@ActiveProfiles("test")
class TransactionProcessingServiceTest {

    @Autowired
    private TransactionProcessingService service;

    @Autowired
    private TransactionRepository repository;

    @Autowired
    private TransientFailureSimulator failureSimulator;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        failureSimulator.reset();
    }

    // -----------------------------------------------------------------------
    // Happy-path
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("PROCESSED: valid transaction should be processed successfully")
    void shouldProcessValidTransaction() {
        TransactionRequestDto dto = buildDto("TXN-2001", "REQ-1", 1, "ACC-201",
                TransactionType.CREDIT, new BigDecimal("100"));

        TransactionRequest result = service.process(dto);

        assertThat(result.getStatus()).isEqualTo(TransactionStatus.PROCESSED);
        assertThat(result.getProcessedAt()).isNotNull();
    }

    // -----------------------------------------------------------------------
    // Duplicate scenarios (L2-FR-05, L2-FR-06)
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("DUPLICATE: same transactionId submitted twice should not re-process")
    void shouldDetectDuplicateTransactionId() {
        // First submission
        service.process(buildDto("TXN-2001", "REQ-1", 1, "ACC-201",
                TransactionType.CREDIT, new BigDecimal("100")));

        // Second submission — different requestId but same transactionId
        TransactionRequest result = service.process(
                buildDto("TXN-2001", "REQ-1-DUPLICATE", 1, "ACC-201",
                        TransactionType.CREDIT, new BigDecimal("100")));

        assertThat(result.getStatus()).isEqualTo(TransactionStatus.DUPLICATE);
    }

    @Test
    @DisplayName("DUPLICATE: same requestId submitted twice should return existing record")
    void shouldDetectDuplicateRequestId() {
        service.process(buildDto("TXN-2001", "REQ-1", 1, "ACC-201",
                TransactionType.CREDIT, new BigDecimal("100")));

        // Exact same request replayed
        TransactionRequest result = service.process(
                buildDto("TXN-2001", "REQ-1", 1, "ACC-201",
                        TransactionType.CREDIT, new BigDecimal("100")));

        // Status is whatever the original reached (PROCESSED), not a new DUPLICATE
        assertThat(result.getStatus()).isEqualTo(TransactionStatus.PROCESSED);

        // Only one record in DB
        assertThat(repository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("DUPLICATE: REQ-2-DUP after TXN-2002 processed should be marked DUPLICATE")
    void shouldMarkDuplicateFromTestData() {
        // Process TXN-2002 with REQ-2 first
        service.process(buildDto("TXN-2002", "REQ-2", 2, "ACC-201",
                TransactionType.DEBIT, new BigDecimal("40")));
        // Process sequence 1 so sequence 2 can drain
        // In test data order, seq 1 arrives second — let's set up correctly:
        // We need seq 1 first
        repository.deleteAll();

        service.process(buildDto("TXN-2001", "REQ-1", 1, "ACC-201",
                TransactionType.CREDIT, new BigDecimal("100")));
        service.process(buildDto("TXN-2002", "REQ-2", 2, "ACC-201",
                TransactionType.DEBIT, new BigDecimal("40")));

        // Now duplicate
        TransactionRequest dup = service.process(
                buildDto("TXN-2002", "REQ-2-DUP", 2, "ACC-201",
                        TransactionType.DEBIT, new BigDecimal("40")));

        assertThat(dup.getStatus()).isEqualTo(TransactionStatus.DUPLICATE);
    }

    // -----------------------------------------------------------------------
    // Out-of-order scenarios (L2-FR-07)
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("PENDING_SEQUENCE: seq=2 arrives before seq=1 should be held")
    void shouldHoldOutOfOrderTransaction() {
        // seq 2 arrives first
        TransactionRequest result = service.process(
                buildDto("TXN-2002", "REQ-2", 2, "ACC-201",
                        TransactionType.DEBIT, new BigDecimal("40")));

        assertThat(result.getStatus()).isEqualTo(TransactionStatus.PENDING_SEQUENCE);
    }

    @Test
    @DisplayName("DRAIN: seq=1 arriving after seq=2 should trigger seq=2 to process")
    void shouldDrainPendingSequenceAfterPriorArrives() {
        // seq 2 arrives first -> PENDING_SEQUENCE
        service.process(buildDto("TXN-2002", "REQ-2", 2, "ACC-201",
                TransactionType.DEBIT, new BigDecimal("40")));

        // seq 1 arrives -> PROCESSED; should also drain seq 2
        service.process(buildDto("TXN-2001", "REQ-1", 1, "ACC-201",
                TransactionType.CREDIT, new BigDecimal("100")));

        // Both should now be PROCESSED
        List<TransactionRequest> all = repository.findAll();
        assertThat(all).allMatch(t -> t.getStatus() == TransactionStatus.PROCESSED);
    }

    // -----------------------------------------------------------------------
    // Invalid records (L2-FR-02)
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("FAILED: negative amount should fail validation")
    void shouldFailOnNegativeAmount() {
        TransactionRequest result = service.process(
                buildDto("TXN-2004", "REQ-4", 4, "ACC-202",
                        TransactionType.DEBIT, new BigDecimal("-10")));

        assertThat(result.getStatus()).isEqualTo(TransactionStatus.FAILED);
        assertThat(result.getFailureReason()).contains("Amount must be positive");
    }

    @Test
    @DisplayName("FAILED: invalid accountId format should fail validation")
    void shouldFailOnInvalidAccountId() {
        TransactionRequest result = service.process(
                buildDto("TXN-INVALID", "REQ-INV", 1, "BADACCOUNT",
                        TransactionType.DEBIT, new BigDecimal("10")));

        assertThat(result.getStatus()).isEqualTo(TransactionStatus.FAILED);
        assertThat(result.getFailureReason()).contains("Invalid accountId format");
    }

    @Test
    @DisplayName("ISOLATION: failed record should not block subsequent valid records")
    void shouldIsolateFailed() {
        // Invalid record
        service.process(buildDto("TXN-BAD", "REQ-BAD", 1, "BADACCOUNT",
                TransactionType.DEBIT, new BigDecimal("-5")));

        // Valid record on different account
        TransactionRequest valid = service.process(
                buildDto("TXN-GOOD", "REQ-GOOD", 1, "ACC-999",
                        TransactionType.CREDIT, new BigDecimal("50")));

        assertThat(valid.getStatus()).isEqualTo(TransactionStatus.PROCESSED);
    }

    // -----------------------------------------------------------------------
    // Retry scenarios (L2-FR-08, L2-FR-09)
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("RETRY_PENDING: transient failure should set status to RETRY_PENDING")
    void shouldSetRetryPendingOnTransientFailure() {
        // TXN-2005 is configured to fail transiently on first attempt
        service.process(buildDto("TXN-2005", "REQ-5", 1, "ACC-203",
                TransactionType.CREDIT, new BigDecimal("500")));

        // Need seq 1 for ACC-203 — first process on this account, seq 1 is fine
        TransactionRequest txn = repository.findByTransactionId("TXN-2005").orElseThrow();
        assertThat(txn.getStatus()).isEqualTo(TransactionStatus.RETRY_PENDING);
        assertThat(txn.getRetryCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("RETRY_SUCCESS: retry should succeed on second attempt (no duplicate effect)")
    void shouldSucceedOnRetry() {
        service.process(buildDto("TXN-2005", "REQ-5", 1, "ACC-203",
                TransactionType.CREDIT, new BigDecimal("500")));

        // Trigger retry
        service.retryPending();

        TransactionRequest txn = repository.findByTransactionId("TXN-2005").orElseThrow();
        assertThat(txn.getStatus()).isEqualTo(TransactionStatus.PROCESSED);
        // Still only one record — no duplicate side effect
        assertThat(repository.findAll().stream()
                .filter(t -> "TXN-2005".equals(t.getTransactionId()))
                .count()).isEqualTo(1);
    }

    // -----------------------------------------------------------------------
    // Processing summary (L2-FR-11)
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("SUMMARY: counts by status should be accurate after batch")
    void shouldProduceAccurateSummary() {
        // Process the full suggested test data (adapted to hit seq correctly)
        service.process(buildDto("TXN-2001", "REQ-1", 1, "ACC-201",
                TransactionType.CREDIT, new BigDecimal("100")));   // PROCESSED
        service.process(buildDto("TXN-2002", "REQ-2", 2, "ACC-201",
                TransactionType.DEBIT, new BigDecimal("40")));     // PROCESSED (seq drained)
        service.process(buildDto("TXN-2002", "REQ-2-DUP", 2, "ACC-201",
                TransactionType.DEBIT, new BigDecimal("40")));     // DUPLICATE
        service.process(buildDto("TXN-2003", "REQ-3", 3, "ACC-201",
                TransactionType.CREDIT, new BigDecimal("25")));    // PROCESSED
        service.process(buildDto("TXN-2004", "REQ-4", 4, "ACC-202",
                TransactionType.DEBIT, new BigDecimal("-10")));    // FAILED

        ProcessingSummary summary = service.buildSummary();

        assertThat(summary.getProcessed()).isEqualTo(3);
        assertThat(summary.getDuplicate()).isEqualTo(1);
        assertThat(summary.getFailed()).isEqualTo(1);
        assertThat(summary.getTotal()).isEqualTo(5);
    }

    // -----------------------------------------------------------------------
    // Helper
    // -----------------------------------------------------------------------

    private TransactionRequestDto buildDto(String txnId, String reqId, int seq,
                                            String accountId, TransactionType type,
                                            BigDecimal amount) {
        return TransactionRequestDto.builder()
                .transactionId(txnId)
                .requestId(reqId)
                .sequence(seq)
                .accountId(accountId)
                .type(type)
                .amount(amount)
                .build();
    }
}
