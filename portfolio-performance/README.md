# Portfolio Performance — Daily Return API

A Spring Boot REST API that calculates daily portfolio return and classifies results.

## Endpoint

```
POST /api/performance/daily-return
```

### Request Body

```json
{
  "portfolioId": "PF-1001",
  "valuationDate": "2026-06-14",
  "beginMarketValue": 1000000,
  "endMarketValue": 1035000,
  "netCashFlow": 10000,
  "benchmarkReturnPct": 1.8,
  "currency": "USD",
  "requestedBy": "advisor01"
}
```

### Response Body

```json
{
  "portfolioId": "PF-1001",
  "valuationDate": "2026-06-14",
  "portfolioReturnPct": 2.5,
  "benchmarkReturnPct": 1.8,
  "excessReturnPct": 0.7,
  "status": "VALID",
  "reasons": [],
  "processedAt": "2026-06-14T10:30:00Z"
}
```

### Status Values

| Status | Condition |
|---|---|
| `VALID` | All checks pass |
| `REVIEW_REQUIRED` | Return deviates > 5% from benchmark, or \|netCashFlow\| > 20% of beginMarketValue |
| `INVALID_INPUT` | beginMarketValue < 0, endMarketValue < 0, currency missing, or beginValue=0 & endValue≠0 |

---

## How to Run

### Prerequisites
- Java 17+
- Maven 3.8+

### Build & Run

```bash
# Clone / enter directory
cd portfolio-performance

# Run tests
mvn test

# Start the server
mvn spring-boot:run
```

The server starts at `http://localhost:8080`.

### Test with curl

```bash
curl -X POST http://localhost:8080/api/performance/daily-return \
  -H "Content-Type: application/json" \
  -d '{
    "portfolioId": "PF-1001",
    "valuationDate": "2026-06-14",
    "beginMarketValue": 1000000,
    "endMarketValue": 1035000,
    "netCashFlow": 10000,
    "benchmarkReturnPct": 1.8,
    "currency": "USD",
    "requestedBy": "advisor01"
  }'
```

---

## Project Structure

```
src/
├── main/java/com/portfolio/performance/
│   ├── PortfolioPerformanceApplication.java   # Entry point
│   ├── controller/
│   │   └── PerformanceController.java         # REST endpoint
│   ├── service/
│   │   └── PerformanceCalculationService.java # Business logic
│   ├── model/
│   │   ├── DailyReturnRequest.java            # Request DTO
│   │   └── DailyReturnResponse.java           # Response DTO
│   └── exception/
│       ├── InvalidInputException.java         # Domain exception
│       └── GlobalExceptionHandler.java        # Centralized error handling
└── test/java/com/portfolio/performance/
    └── service/
        └── PerformanceCalculationServiceTest.java  # Unit tests
```

---

## Assumptions

1. `beginMarketValue == 0` and `endMarketValue == 0` is treated as a valid edge case returning 0% return.
2. `netCashFlow` can be negative (withdrawals) — absolute value is used for the 20% threshold check.
3. `benchmarkReturnPct` is provided as a percentage (e.g., `1.8` means 1.8%), not a decimal.
4. `valuationDate` is stored as a string; no date parsing/validation is performed (not required by spec).
5. Response `processedAt` is set to UTC instant at time of processing.

---

## Custom Agent — CalculationReviewer Instructions

Located inline in `PerformanceCalculationService.java` as a Javadoc block:

```
CalculationReviewer Agent Instructions:
- Validate all inputs strictly before any calculation.
- Use the formula: ((endValue - beginValue - netCashFlow) / beginValue) * 100
- Flag for REVIEW_REQUIRED when deviation from benchmark > 5% or |netCashFlow| > 20% of beginValue.
- Return VALID only when all checks pass with no anomalies.
```

---

## Prompt Log (GitHub Copilot)

1. "Generate a Spring Boot REST controller for POST /api/performance/daily-return that accepts a JSON body with portfolioId, beginMarketValue, endMarketValue, netCashFlow, benchmarkReturnPct, currency"
2. "Write a service method that calculates portfolio return using ((endValue - beginValue - netCashFlow) / beginValue) * 100 and returns REVIEW_REQUIRED if deviation from benchmark exceeds 5%"
3. "Add input validation: reject with InvalidInputException if beginMarketValue < 0, endMarketValue < 0, currency is blank, or beginValue is 0 and endValue is non-zero"
4. "Create a GlobalExceptionHandler using @RestControllerAdvice that catches InvalidInputException and returns a response with status INVALID_INPUT"
5. "Generate JUnit 5 tests covering: valid standard case, REVIEW_REQUIRED for benchmark deviation, REVIEW_REQUIRED for high cash flow, and all INVALID_INPUT edge cases"

---

## AI Usage Summary

- **Copilot helped with:** Boilerplate DTO structure, test scaffolding with @BeforeEach and helper builder method, @RestControllerAdvice exception handler pattern.
- **Manually corrected:** Rule 4 logic (beginValue=0 AND endValue≠0 is invalid, but both=0 is valid), rounding precision for portfolioReturnPct, ensuring excessReturnPct is calculated after rounding.
- **Remaining manual work:** Business rule ordering (validation before calculation), threshold constants extraction for maintainability.
