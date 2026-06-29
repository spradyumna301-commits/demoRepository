# FDE L2 — Transaction Processing Service

## Prerequisites
- Java 17+
- Maven 3.8+

## Run the Application

```bash
cd transaction-service
mvn spring-boot:run
```

Server starts at: http://localhost:8080

## Run Unit Tests

```bash
mvn test
```

All 10 tests covering duplicate, out-of-order, invalid, and retry scenarios.

## API Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| POST | /api/transactions | Process single transaction |
| POST | /api/transactions/batch | Process batch, get summary |
| GET | /api/transactions | List all transactions |
| GET | /api/transactions/summary | Get counts by status |
| POST | /api/transactions/retry | Manually trigger retry |

## H2 Console (dev)

URL: http://localhost:8080/h2-console  
JDBC URL: `jdbc:h2:mem:transactiondb`  
User: `sa` | Password: (empty)

## Quick Test with curl

```bash
# Single valid transaction
curl -X POST http://localhost:8080/api/transactions \
  -H "Content-Type: application/json" \
  -d '{"transactionId":"TXN-2001","requestId":"REQ-1","sequence":1,"accountId":"ACC-201","type":"CREDIT","amount":100}'

# Full batch (see SAMPLE_IO.md for body)
curl -X POST http://localhost:8080/api/transactions/batch \
  -H "Content-Type: application/json" \
  -d @sample_input.json

# Get summary
curl http://localhost:8080/api/transactions/summary

# Trigger retry manually
curl -X POST http://localhost:8080/api/transactions/retry
```

## Configuration

| Property | Default | Description |
|---|---|---|
| `transaction.retry.max-attempts` | 3 | Max retry attempts before FAILED |
| `transaction.retry.delay-ms` | 10000 | Retry scheduler interval (ms) |
