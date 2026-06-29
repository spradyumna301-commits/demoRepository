package com.fde.processor.service;

import com.fde.processor.model.request.BatchRequest;
import com.fde.processor.model.request.TransactionRequest;
import com.fde.processor.model.response.BatchResponse;
import com.fde.processor.model.response.TransactionResult;
import com.fde.processor.repository.TransactionStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransactionBatchProcessorServiceTest {

    private TransactionBatchProcessorService service;
    private TransactionStore store;

    @BeforeEach
    void setUp() {
        store = new TransactionStore();
        TransactionValidationService validationService = new TransactionValidationService();
        service = new TransactionBatchProcessorService(store, validationService);
    }

    // ─── Helper ──────────────────────────────────────────────────────────────

    private TransactionRequest txn(String txnId, String reqId, String accountId,
                                    String type, Double amount, Integer seq) {
        TransactionRequest t = new TransactionRequest();
        t.setTransactionId(txnId);
        t.setRequestId(reqId);
        t.setAccountId(accountId);
        t.setTransactionType(type);
        t.setAmount(amount);
        t.setCurrency("USD");
        t.setSequenceNumber(seq);
        return t;
    }

    private BatchRequest batch(String batchId, TransactionRequest... txns) {
        BatchRequest b = new BatchRequest();
        b.setBatchId(batchId);
        b.setTransactions(List.of(txns));
        return b;
    }

    private TransactionResult findResult(BatchResponse resp, String txnId) {
        return resp.getResults().stream()
                .filter(r -> txnId.equals(r.getTransactionId()))
                .findFirst().orElseThrow();
    }

    // ─── Test 1: Normal processing (TXN-1001 CREDIT, TXN-1002 DEBIT) ────────

    @Test
    @DisplayName("Input 1 & 2: TXN-1001 CREDIT and TXN-1002 DEBIT are both PROCESSED")
    void testNormalProcessing() {
        BatchRequest req = batch("BATCH-01",
                txn("TXN-1001", "REQ-1", "ACC-101", "CREDIT", 100.0, 1),
                txn("TXN-1002", "REQ-2", "ACC-101", "DEBIT",  50.0,  2));

        BatchResponse resp = service.processBatch(req);

        assertEquals(2, resp.getSummary().getTotalReceived());
        assertEquals(2, resp.getSummary().getTotalProcessed());
        assertEquals(0, resp.getSummary().getTotalDuplicates());
        assertEquals(0, resp.getSummary().getTotalFailed());

        assertEquals("PROCESSED", findResult(resp, "TXN-1001").getStatus());
        assertEquals("PROCESSED", findResult(resp, "TXN-1002").getStatus());
    }

    // ─── Test 2: Duplicate transactionId (TXN-1001 sent twice) ──────────────

    @Test
    @DisplayName("Input 3: TXN-1001 duplicate transactionId is marked DUPLICATE")
    void testDuplicateTransactionId() {
        // First process TXN-1001
        service.processBatch(batch("BATCH-01",
                txn("TXN-1001", "REQ-1", "ACC-101", "CREDIT", 100.0, null)));

        // Now submit duplicate with different requestId (REQ-1-DUP) but same transactionId
        BatchResponse resp = service.processBatch(batch("BATCH-02",
                txn("TXN-1001", "REQ-1-DUP", "ACC-101", "CREDIT", 100.0, null)));

        TransactionResult result = findResult(resp, "TXN-1001");
        assertEquals("DUPLICATE", result.getStatus());
        assertEquals(0, resp.getSummary().getTotalProcessed());
        assertEquals(1, resp.getSummary().getTotalDuplicates());
    }

    // ─── Test 3: Duplicate requestId detection ───────────────────────────────

    @Test
    @DisplayName("Duplicate requestId with different transactionId is marked DUPLICATE")
    void testDuplicateRequestId() {
        // First request — REQ-1 processed
        service.processBatch(batch("BATCH-01",
                txn("TXN-1001", "REQ-1", "ACC-101", "CREDIT", 100.0, null)));

        // Same REQ-1 requestId, different transactionId — still a duplicate
        BatchResponse resp = service.processBatch(batch("BATCH-02",
                txn("TXN-9999", "REQ-1", "ACC-101", "CREDIT", 100.0, null)));

        TransactionResult result = findResult(resp, "TXN-9999");
        assertEquals("DUPLICATE", result.getStatus());
        assertTrue(result.getFailureReason().contains("REQ-1"));
    }

    // ─── Test 4: New unique transaction (TXN-1003 different account) ─────────

    @Test
    @DisplayName("Input 4: TXN-1003 for ACC-102 CREDIT 200 is PROCESSED")
    void testNewUniqueTransaction() {
        BatchResponse resp = service.processBatch(batch("BATCH-01",
                txn("TXN-1003", "REQ-3", "ACC-102", "CREDIT", 200.0, null)));

        assertEquals("PROCESSED", findResult(resp, "TXN-1003").getStatus());
        assertEquals(1, resp.getSummary().getTotalProcessed());
    }

    // ─── Test 5: Failed validation — blank transactionId ─────────────────────

    @Test
    @DisplayName("Input 5: blank transactionId is rejected as FAILED with validation error")
    void testFailedValidationBlankTransactionId() {
        TransactionRequest invalid = txn(null, "REQ-4", "ACC-103", "DEBIT", 20.0, null);

        BatchResponse resp = service.processBatch(batch("BATCH-01", invalid));

        TransactionResult result = resp.getResults().get(0);
        assertEquals("FAILED", result.getStatus());
        assertNotNull(result.getFailureReason());
        assertTrue(result.getFailureReason().contains("transactionId is required"));
        assertEquals(1, resp.getSummary().getTotalFailed());
    }

    // ─── Test 6: Full spec test data (all 5 inputs in one batch) ─────────────

    @Test
    @DisplayName("Full spec batch: 5 inputs produce correct statuses")
    void testFullSpecBatch() {
        // Input 3 (duplicate) sent first in a separate batch so TXN-1001 is already processed
        service.processBatch(batch("BATCH-SEED",
                txn("TXN-1001", "REQ-1", "ACC-101", "CREDIT", 100.0, 1)));

        BatchRequest mainBatch = batch("BATCH-MAIN",
                txn("TXN-1002", "REQ-2",     "ACC-101", "DEBIT",  50.0,  2),
                txn("TXN-1001", "REQ-1-DUP", "ACC-101", "CREDIT", 100.0, 3),  // duplicate
                txn("TXN-1003", "REQ-3",     "ACC-102", "CREDIT", 200.0, 4),
                txn(null,       "REQ-4",     "ACC-103", "DEBIT",  20.0,  5)); // invalid

        BatchResponse resp = service.processBatch(mainBatch);

        assertEquals(4, resp.getSummary().getTotalReceived());
        assertEquals(2, resp.getSummary().getTotalProcessed());  // TXN-1002, TXN-1003
        assertEquals(1, resp.getSummary().getTotalDuplicates()); // TXN-1001
        assertEquals(1, resp.getSummary().getTotalFailed());     // blank transactionId
    }

    // ─── Test 7: Out-of-order input handled gracefully ───────────────────────

    @Test
    @DisplayName("Out-of-order sequenceNumbers are sorted and all PROCESSED")
    void testOutOfOrderProcessing() {
        BatchRequest req = batch("BATCH-OOO",
                txn("TXN-003", "REQ-C", "ACC-201", "CREDIT", 300.0, 3),
                txn("TXN-001", "REQ-A", "ACC-201", "CREDIT", 100.0, 1),
                txn("TXN-002", "REQ-B", "ACC-201", "DEBIT",  200.0, 2));

        BatchResponse resp = service.processBatch(req);

        // All 3 must be PROCESSED regardless of input order
        assertEquals(3, resp.getSummary().getTotalProcessed());
        assertEquals(0, resp.getSummary().getTotalFailed());
        resp.getResults().forEach(r -> assertEquals("PROCESSED", r.getStatus()));
    }

    // ─── Test 8: Validation — invalid transaction type ───────────────────────

    @Test
    @DisplayName("Invalid transactionType is rejected with clear error message")
    void testInvalidTransactionType() {
        TransactionRequest invalid = txn("TXN-BAD", "REQ-X", "ACC-999", "WIRE", 500.0, null);
        BatchResponse resp = service.processBatch(batch("BATCH-V", invalid));

        TransactionResult result = findResult(resp, "TXN-BAD");
        assertEquals("FAILED", result.getStatus());
        assertTrue(result.getFailureReason().contains("CREDIT, DEBIT, REVERSAL"));
    }

    // ─── Test 9: Idempotency — same batch submitted twice ────────────────────

    @Test
    @DisplayName("Submitting the same batch twice — second run produces all DUPLICATEs")
    void testIdempotentBatchResubmission() {
        BatchRequest req = batch("BATCH-IDEM",
                txn("TXN-A", "REQ-A", "ACC-301", "CREDIT", 100.0, null),
                txn("TXN-B", "REQ-B", "ACC-301", "DEBIT",  50.0,  null));

        BatchResponse first  = service.processBatch(req);
        BatchResponse second = service.processBatch(req);

        assertEquals(2, first.getSummary().getTotalProcessed());
        assertEquals(2, second.getSummary().getTotalDuplicates());
        assertEquals(0, second.getSummary().getTotalProcessed());
    }
}
