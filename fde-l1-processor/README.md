# FDE L1: Background Transaction Processor

A lightweight Spring Boot background transaction processing service that safely handles duplicate requests, out-of-order batches, validation failures, and transient errors.

---

## How to Run

**Prerequisites:** Java 17+, Maven 3.8+

```bash
cd fde-l1-processor

# Run all 9 tests
mvn test

# Start the server
mvn spring-boot:run
```

Server starts at `http://localhost:8080`.

---

## API

### Endpoint
```
POST /api/transactions/process
Content-Type: application/json
```

### Sample Request (spec test data)

```json
{
  "batchId": "BATCH-001",
  "transactions": [
    {"transactionId": "TXN-1001", "requestId": "REQ-1",     "accountId": "ACC-101", "transactionType": "CREDIT", "amount": 100, "currency": "USD", "sequenceNumber": 1},
    {"transactionId": "TXN-1002", "requestId": "REQ-2",     "accountId": "ACC-101", "transactionType": "DEBIT",  "amount": 50,  "currency": "USD", "sequenceNumber": 2},
    {"transactionId": "TXN-1001", "requestId": "REQ-1-DUP", "accountId": "ACC-101", "transactionType": "CREDIT", "amount": 100, "currency": "USD", "sequenceNumber": 3},
    {"transactionId": "TXN-1003", "requestId": "REQ-3",     "accountId": "ACC-102", "transactionType": "CREDIT", "amount": 200, "currency": "USD", "sequenceNumber": 4},
    {"transactionId": null,       "requestId": "REQ-4",     "accountId": "ACC-103", "transactionType": "DEBIT",  "amount": 20,  "currency": "USD", "sequenceNumber": 5}
  ]
}
```

### Sample Response

```json
{
  "batchId": "BATCH-001",
  "summary": {
    "totalReceived": 5,
    "totalProcessed": 2,
    "totalDuplicates": 1,
    "totalFailed": 2
  },
  "results": [
    {"transactionId": "TXN-1001", "requestId": "REQ-1",     "status": "PROCESSED",  "failureReason": null},
    {"transactionId": "TXN-1002", "requestId": "REQ-2",     "status": "PROCESSED",  "failureReason": null},
    {"transactionId": "TXN-1001", "requestId": "REQ-1-DUP", "status": "DUPLICATE",  "failureReason": "Duplicate transactionId: already PROCESSED"},
    {"transactionId": "TXN-1003", "requestId": "REQ-3",     "status": "PROCESSED",  "failureReason": null},
    {"transactionId": null,       "requestId": "REQ-4",     "status": "FAILED",      "failureReason": "transactionId is required"}
  ],
  "processedAt": "2026-06-29T..."
}
```

---

## Project Structure

```
src/main/java/com/fde/processor/
├── TransactionProcessorApplication.java
├── controller/
│   └── TransactionController.java          # POST /api/transactions/process
├── service/
│   ├── TransactionBatchProcessorService.java  # All L1-FR requirements
│   └── TransactionValidationService.java      # Field validation
├── model/
│   ├── request/   BatchRequest, TransactionRequest
│   ├── response/  BatchResponse, TransactionResult, ProcessingSummary
│   └── entity/    TransactionRecord (state tracking)
├── repository/
│   └── TransactionStore.java              # In-memory idempotency store
└── exception/
    └── GlobalExceptionHandler.java
test/
└── TransactionBatchProcessorServiceTest.java  # 9 tests
```

---

## Functional Requirements Coverage

| ID | Requirement | Implementation |
|---|---|---|
| L1-FR-01 | Accept a collection of transaction requests | `BatchRequest` with `List<TransactionRequest>` |
| L1-FR-02 | Validate mandatory fields | `TransactionValidationService` |
| L1-FR-03 | Process each unique transaction only once | `TransactionStore.isTransactionDuplicate()` |
| L1-FR-04 | Detect duplicates by transactionId or requestId | Dual-key check in `TransactionStore` |
| L1-FR-05 | Do not apply duplicate effects more than once | Skip `applyTransactionEffect()` for duplicates |
| L1-FR-06 | Mark duplicate records clearly in result | `status: "DUPLICATE"` with reason |
| L1-FR-07 | Handle out-of-order input without failing | Sort by `sequenceNumber` before processing |
| L1-FR-08 | Generate a processing summary | `ProcessingSummary` in `BatchResponse` |
| L1-FR-09 | Include basic tests or demonstrable test scenarios | 9 JUnit 5 tests |

---

## Design Notes

### Idempotency (6.1)
Two-level deduplication:
1. **transactionId** — primary business key. Once `PROCESSED`, any repeat is `DUPLICATE`.
2. **requestId** — retry/idempotency key. Prevents duplicate effects even if a client retries with a new transactionId but the same requestId.

Both keyed on `ConcurrentHashMap` for thread-safety. **Production**: replace with Redis or DB unique constraint.

### Ordering (6.2)
Transactions with `sequenceNumber` are sorted ascending before processing. Those without are placed at the end. Out-of-order input never fails the batch — it's a sort-then-process model.

### Resilience (6.3)
Each transaction is retried once on transient exception. After max retries it's marked `FAILED` and the batch continues. **Production**: exponential backoff, dead-letter queue.

### Data Consistency (6.4)
Status transitions (`RECEIVED → PROCESSING → PROCESSED`) are committed atomically to the in-memory store before moving to the next transaction. No partial state is persisted on failure.

### Security (6.6)
- Sensitive fields (accountId, amount) are not logged beyond DEBUG level.
- No hardcoded secrets.
- All input validated before processing.

### Known Limitations
- In-memory store resets on restart (no persistence).
- No distributed locking (single JVM only).
- No message broker integration.
- No authentication/authorization.

---

## Prompt Log (GitHub Copilot)

1. "Scaffold Spring Boot 3 project for POST /api/transactions/process accepting a batch of transaction requests"
2. "Write a TransactionValidationService that validates mandatory fields: transactionId, accountId, transactionType (CREDIT/DEBIT/REVERSAL), amount > 0, currency"
3. "Implement idempotency in TransactionStore using ConcurrentHashMap with dual-key check on transactionId and requestId"
4. "Write batch processing service that sorts by sequenceNumber, validates each transaction, checks duplicates, applies effect, retries once on failure"
5. "Generate 9 JUnit 5 tests covering: normal processing, duplicate transactionId, duplicate requestId, out-of-order, invalid type, batch resubmission idempotency, full spec test data"

---

## AI Usage Summary

- **Copilot helped with:** ConcurrentHashMap pattern for thread-safe store, switch expression for applyTransactionEffect, test builder helper methods, Comparator.comparingInt for ordering.
- **Manually corrected:** Dual-key idempotency design (transactionId AND requestId independently), retry count tracking on TransactionRecord, ensuring failed validations don't pollute the store, test isolation via `store.clear()` replaced with fresh store per test.
- **If more time were available:** Persistent store (H2/PostgreSQL), distributed locking with Redis, message broker integration (Kafka), Spring Retry for exponential backoff, OpenAPI docs.
