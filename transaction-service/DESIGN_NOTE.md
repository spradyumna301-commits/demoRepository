# FDE L2 Transaction Processing Service — Design Note

## 1. Architecture

```
┌─────────────────────────────────────────────────────────┐
│                    Input Adapter Layer                   │
│     TransactionController (REST)  ← replaceable         │
│     (Could be Kafka consumer / file reader / scheduler)  │
└──────────────────────────┬──────────────────────────────┘
                           │ TransactionRequestDto
┌──────────────────────────▼──────────────────────────────┐
│              Business Processing Layer                   │
│                                                          │
│  ValidationService       ← business rules only          │
│  TransactionProcessingService  ← lifecycle + state       │
│  RetryProcessor          ← scheduled retry              │
│  TransientFailureSimulator ← test/sim injection         │
└──────────────────────────┬──────────────────────────────┘
                           │
┌──────────────────────────▼──────────────────────────────┐
│              Idempotency Store (H2/JPA)                  │
│       TransactionRequest entity                          │
│       Indexed on: transactionId, accountId+sequence      │
└─────────────────────────────────────────────────────────┘
```

## 2. Idempotency Design (L2-FR-05, L2-FR-06)

- **Idempotency key**: `transactionId` (business key)
- **Replay guard**: `requestId` (request-level dedup)
- On every ingest:
  1. Check `requestId` → if exists, return existing record (no-op)
  2. Persist new record in `RECEIVED` state
  3. Validate → fail fast if invalid
  4. Check if `transactionId` already has a `PROCESSED` record → mark `DUPLICATE`
  5. Only if fully new → proceed to execute business logic

**Trade-off**: Using DB as idempotency store is simple and correct for a 2-hour assessment. In production, a Redis cache with TTL would reduce DB load for hot-path duplicate checks.

## 3. Out-of-Order Handling — Option A: Sequence-Based Processing

Each `accountId` has a monotonic `sequence` counter.

**Rule**: Sequence N can only be processed when sequence N-1 is in `PROCESSED` state.

- Sequence 1 is always eligible (baseline anchor).
- If seq N arrives before seq N-1 → stored as `PENDING_SEQUENCE`.
- After seq N-1 processes, `drainPendingSequences(accountId)` runs and processes N, N+1, ... in order as long as each predecessor is satisfied.

**Missing sequences** are reported: any `PENDING_SEQUENCE` record in the summary output signals a gap.

**Trade-off vs Option B (State-Based)**:
- Option A is simpler and deterministic for financial ledgers where ordering matters.
- Option B is better for event-sourced domain models with explicit state machines.
- Option C (Latest-State) is suitable for idempotent "last write wins" scenarios.

For debit/credit transactions where ordering affects balance correctness, Option A is the right choice.

## 4. Duplicate Detection Logic

```
Incoming request
      │
      ▼
findByRequestId(requestId) ─── found? ──► return existing (no-op)
      │ not found
      ▼
Save as RECEIVED
      │
      ▼
validate() ────────────── fail? ──► FAILED
      │ pass
      ▼
findByTransactionId(txnId)
where status = PROCESSED ── found? ──► DUPLICATE
      │ not found
      ▼
isSequenceReady? ─────── no ──► PENDING_SEQUENCE
      │ yes
      ▼
executeBusinessLogic()
      │
      ▼
shouldFailTransiently? ── yes ──► RETRY_PENDING (retryCount++)
      │ no
      ▼
PROCESSED → drainPendingSequences()
```

## 5. Retry and Failure Handling (L2-FR-08, L2-FR-09)

- Transient failure sets `status = RETRY_PENDING`, increments `retryCount`.
- `RetryProcessor` runs every 10 seconds (configurable via `transaction.retry.delay-ms`).
- Max attempts: `transaction.retry.max-attempts` (default 3). Exhausted → `FAILED`.
- **No duplicate side effect**: idempotency check runs inside `executeBusinessLogic` on every attempt. If by any race condition a duplicate PROCESSED record exists, the retry will detect it and skip.

## 6. Transaction Status Lifecycle

```
RECEIVED → PROCESSING → PROCESSED
                    └──► DUPLICATE
                    └──► FAILED
                    └──► RETRY_PENDING → (retry) → PROCESSED / FAILED
         └──► PENDING_SEQUENCE → (drain) → PROCESSING → PROCESSED
```

## 7. Observability Approach

- **Structured logging** with `[TAG]` prefixes: `[INGEST]`, `[DUPLICATE-TXN]`, `[OUT-OF-ORDER]`, `[TRANSIENT-FAILURE]`, `[RETRY]`, `[PROCESSED]`, `[FAILED]`
- **Processing summary endpoint**: `GET /api/transactions/summary` returns counts by status
- **Spring Actuator**: `/actuator/health`, `/actuator/metrics`
- **H2 Console**: `/h2-console` for local state inspection

## 8. Production Hardening Recommendations

| Area | Recommendation |
|---|---|
| Persistence | Replace H2 with PostgreSQL; add `@Version` for optimistic locking |
| Idempotency Store | Add Redis cache in front of DB for high-throughput dedup |
| Queue | Replace REST input with Kafka consumer; commit offset only on PROCESSED |
| Retry | Replace `@Scheduled` with exponential backoff + dead-letter queue |
| Concurrency | Add `@Lock(LockModeType.PESSIMISTIC_WRITE)` on idempotency check for multi-instance |
| Monitoring | Export metrics to Prometheus; alert on RETRY_PENDING count > threshold |
| Security | Add API key / OAuth2 to controller; encrypt sensitive fields |
| Sequence gaps | Alert on accounts with `PENDING_SEQUENCE` older than N minutes (possible missing events) |

## 9. AI-Assisted Development

- Claude was used to scaffold the project structure, generate boilerplate (Lombok, JPA mappings, Spring annotations), and review design trade-offs between the three out-of-order handling options.
- All generated code was manually validated against the spec requirements (L2-FR-01 through L2-FR-12) and the acceptance criteria.
- Business logic (idempotency flow, sequence drain algorithm, retry count guard) was designed by the candidate and reviewed for correctness against the test data in section 9.8.
