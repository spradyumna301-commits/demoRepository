# FDE-2: Portfolio Performance Attribution API
**Epic ID:** PPC-API-FDE2-02  
**Endpoint:** `POST /api/performance/attribution`

---

## What This Builds

A backend-first API that:
- Calculates contribution to return per asset group (Equity, Fixed Income, Cash, etc.)
- Handles partial pricing failure gracefully via fallback pricing
- Returns resiliency metadata: `pricingMode`, `degraded` flag, and `warnings`
- Enforces idempotency by `requestId` within the same run context

---

## How to Run

**Prerequisites:** Java 17+, Maven 3.8+

```bash
cd fde2-attribution

# Run all 7 tests
mvn test

# Start the server
mvn spring-boot:run
```

Server starts at `http://localhost:8080`.

---

## API Contract

### Request

```
POST /api/performance/attribution
Content-Type: application/json
```

```json
{
  "requestId": "ATTR-2001",
  "portfolioId": "PF-2201",
  "valuationDate": "2026-06-14",
  "groups": [
    {"groupName": "Equity",      "weightPct": 60, "returnPct": 1.5},
    {"groupName": "FixedIncome", "weightPct": 30, "returnPct": 0.4},
    {"groupName": "Cash",        "weightPct": 10, "returnPct": null, "fallbackReturnPct": 0.05}
  ],
  "currency": "USD",
  "requestedBy": "advisor02"
}
```

### Response

```json
{
  "requestId": "ATTR-2001",
  "portfolioId": "PF-2201",
  "valuationDate": "2026-06-14",
  "totalContributionPct": 1.025,
  "groupContributions": [
    {"groupName": "Equity",      "contributionPct": 0.9,   "pricingMode": "PRIMARY"},
    {"groupName": "FixedIncome", "contributionPct": 0.12,  "pricingMode": "PRIMARY"},
    {"groupName": "Cash",        "contributionPct": 0.005, "pricingMode": "FALLBACK_USED"}
  ],
  "status": "VALID",
  "degraded": false,
  "warnings": ["Fallback pricing used for Cash"],
  "processedAt": "2026-06-14T10:45:00Z"
}
```

---

## Business Rules (All 8–15 implemented)

| Rule | Behavior |
|---|---|
| 8 | Reject `INVALID_INPUT` if total weight < 99% or > 101% |
| 9 | Contribution per group = `weightPct * returnPct / 100` |
| 10 | Total contribution = sum of group contributions |
| 11 | If `returnPct` is null but `fallbackReturnPct` exists → use fallback, mark `FALLBACK_USED` |
| 12 | If `returnPct` null and no fallback → mark group missing, status = `REVIEW_REQUIRED` |
| 13 | If more than one group missing with no fallback → set `degraded = true` |
| 14 | Same `requestId` = return cached response (idempotent) |
| 15 | Include `pricingMode`, `degraded`, `warnings` in response |

---

## Project Structure

```
src/
├── main/java/com/portfolio/attribution/
│   ├── AttributionApplication.java
│   ├── controller/
│   │   └── AttributionController.java        # POST /api/performance/attribution
│   ├── service/
│   │   └── AttributionService.java           # All business rules + resiliency logic
│   ├── model/
│   │   ├── request/
│   │   │   ├── AttributionRequest.java
│   │   │   └── GroupInput.java
│   │   └── response/
│   │       ├── AttributionResponse.java
│   │       └── GroupContribution.java
│   ├── config/
│   │   └── IdempotencyStore.java             # ConcurrentHashMap idempotency cache
│   └── exception/
│       ├── InvalidInputException.java
│       └── GlobalExceptionHandler.java
└── test/java/com/portfolio/attribution/service/
    └── AttributionServiceTest.java           # 7 tests
```

---

## Resiliency Design Notes

**Why fallback over retry?**  
Pricing delays are common in financial systems. Retrying a delayed pricing source adds latency without guaranteed success. A pre-supplied `fallbackReturnPct` (e.g., prior day's price) allows the calculation to complete with a warning, which is more predictable than waiting.

**Degraded mode:**  
When multiple groups have no pricing at all (no primary, no fallback), the result is too unreliable to process silently — it's flagged as `REVIEW_REQUIRED` with `degraded=true`, allowing downstream systems to decide whether to use the partial result or hold it for re-processing.

**Idempotency:**  
Financial APIs must not double-process requests from retrying clients. The `ConcurrentHashMap`-based store ensures the same `requestId` returns the identical cached response in the same JVM session. In production, replace with Redis for distributed environments.

---

## Custom Agent — ResiliencyReviewer Instructions

Embedded as Javadoc in `AttributionService.java`:

```
ResiliencyReviewer Agent Instructions:
1. If returnPct is null but fallbackReturnPct is provided → use fallback, mark pricingMode=FALLBACK_USED.
2. If returnPct is null and no fallback → mark that group as missing, set status=REVIEW_REQUIRED.
3. If MORE than one group is missing and has no fallback → set degraded=true, status=REVIEW_REQUIRED.
4. Weight total must be in [99%, 101%] — reject with INVALID_INPUT otherwise.
5. Same requestId in same run = return cached response (idempotency).
6. Always emit warnings describing fallback usage and missing groups for observability.
```

---

## Prompt Log (GitHub Copilot)

1. "Scaffold a Spring Boot 3 project for POST /api/performance/attribution with controller/service/model layers"
2. "Write a service that calculates contribution per group as weightPct * returnPct / 100, validates total weight is between 99 and 101"
3. "Add fallback pricing logic: if returnPct is null but fallbackReturnPct is present, use fallback and mark pricingMode as FALLBACK_USED"
4. "If returnPct is null and no fallback return, collect missing groups and set status to REVIEW_REQUIRED; if multiple missing groups set degraded=true"
5. "Implement idempotency using ConcurrentHashMap — same requestId returns cached AttributionResponse"
6. "Generate JUnit 5 tests for: valid with fallback, review-required single missing, degraded multiple missing, invalid weight low, invalid weight high, idempotency duplicate request, all primary pricing"
7. "Add @RestControllerAdvice GlobalExceptionHandler for InvalidInputException and MethodArgumentNotValidException"

---

## AI Usage Summary

- **Copilot helped with:** Builder pattern for `AttributionResponse`, test helper method structure, `@RestControllerAdvice` boilerplate, logging with SLF4J pattern.
- **Manually corrected:** Degraded flag logic (degraded = multiple missing OR fallback was used while some groups missing), idempotency store returning same object reference for `assertSame` test, rounding applied after summing (not per group) to avoid floating point drift.
- **Remaining if more time available:** Replace in-memory idempotency store with Redis, add `@Retry` on a simulated pricing fetch service, add integration tests with `MockMvc`, add OpenAPI/Swagger documentation.
