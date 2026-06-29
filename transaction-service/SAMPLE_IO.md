# Sample Input & Expected Output

## Batch Request (POST /api/transactions/batch)

```json
[
  {
    "transactionId": "TXN-2002",
    "requestId": "REQ-2",
    "sequence": 2,
    "accountId": "ACC-201",
    "type": "DEBIT",
    "amount": 40
  },
  {
    "transactionId": "TXN-2001",
    "requestId": "REQ-1",
    "sequence": 1,
    "accountId": "ACC-201",
    "type": "CREDIT",
    "amount": 100
  },
  {
    "transactionId": "TXN-2002",
    "requestId": "REQ-2-DUP",
    "sequence": 2,
    "accountId": "ACC-201",
    "type": "DEBIT",
    "amount": 40
  },
  {
    "transactionId": "TXN-2003",
    "requestId": "REQ-3",
    "sequence": 3,
    "accountId": "ACC-201",
    "type": "CREDIT",
    "amount": 25
  },
  {
    "transactionId": "TXN-2004",
    "requestId": "REQ-4",
    "sequence": 4,
    "accountId": "ACC-202",
    "type": "DEBIT",
    "amount": -10
  },
  {
    "transactionId": "TXN-2005",
    "requestId": "REQ-5",
    "sequence": 5,
    "accountId": "ACC-203",
    "type": "CREDIT",
    "amount": 500
  }
]
```

## Expected Processing Summary Response

```json
{
  "total": 6,
  "processed": 3,
  "duplicate": 1,
  "failed": 1,
  "retryPending": 1,
  "pendingSequence": 0,
  "statusBreakdown": {
    "PROCESSED": 3,
    "DUPLICATE": 1,
    "FAILED": 1,
    "RETRY_PENDING": 1
  }
}
```

## Walk-through of Each Record

| Input Order | transactionId | requestId  | seq | account | Expected Outcome                                      |
|-------------|---------------|------------|-----|---------|-------------------------------------------------------|
| 1           | TXN-2002      | REQ-2      | 2   | ACC-201 | PENDING_SEQUENCE (seq 1 not yet processed)            |
| 2           | TXN-2001      | REQ-1      | 1   | ACC-201 | PROCESSED → triggers drain → TXN-2002 now PROCESSED   |
| 3           | TXN-2002      | REQ-2-DUP  | 2   | ACC-201 | DUPLICATE (TXN-2002 already PROCESSED)                |
| 4           | TXN-2003      | REQ-3      | 3   | ACC-201 | PROCESSED (seq 2 satisfied)                           |
| 5           | TXN-2004      | REQ-4      | 4   | ACC-202 | FAILED (amount = -10, fails validation)               |
| 6           | TXN-2005      | REQ-5      | 5   | ACC-203 | RETRY_PENDING (transient failure simulated; seq=5 but first on ACC-203 → seq guard pass) |

## After Retry (POST /api/transactions/retry)

TXN-2005 will be picked up and PROCESSED successfully on second attempt.

Updated summary:
```json
{
  "total": 6,
  "processed": 4,
  "duplicate": 1,
  "failed": 1,
  "retryPending": 0,
  "pendingSequence": 0
}
```
