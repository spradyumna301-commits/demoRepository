package com.fde.processor.model.entity;

import java.time.Instant;

/**
 * Internal representation of a processed transaction.
 * Status lifecycle: RECEIVED → PROCESSING → PROCESSED | DUPLICATE | FAILED
 */
public class TransactionRecord {

    private String transactionId;
    private String requestId;
    private String accountId;
    private String transactionType;
    private Double amount;
    private String currency;
    private Integer sequenceNumber;

    // RECEIVED, PROCESSING, PROCESSED, DUPLICATE, FAILED, RETRY_PENDING
    private String status;

    private String failureReason;
    private Instant processedAt;
    private int retryCount;

    public TransactionRecord(String transactionId, String requestId, String accountId,
                              String transactionType, Double amount, String currency,
                              Integer sequenceNumber) {
        this.transactionId   = transactionId;
        this.requestId       = requestId;
        this.accountId       = accountId;
        this.transactionType = transactionType;
        this.amount          = amount;
        this.currency        = currency;
        this.sequenceNumber  = sequenceNumber;
        this.status          = "RECEIVED";
        this.retryCount      = 0;
        this.processedAt     = Instant.now();
    }

    // Getters & Setters
    public String getTransactionId()   { return transactionId; }
    public String getRequestId()       { return requestId; }
    public String getAccountId()       { return accountId; }
    public String getTransactionType() { return transactionType; }
    public Double getAmount()          { return amount; }
    public String getCurrency()        { return currency; }
    public Integer getSequenceNumber() { return sequenceNumber; }
    public String getStatus()          { return status; }
    public String getFailureReason()   { return failureReason; }
    public Instant getProcessedAt()    { return processedAt; }
    public int getRetryCount()         { return retryCount; }

    public void setStatus(String status)             { this.status = status; this.processedAt = Instant.now(); }
    public void setFailureReason(String reason)      { this.failureReason = reason; }
    public void incrementRetry()                     { this.retryCount++; }
}
