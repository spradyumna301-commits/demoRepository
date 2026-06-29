package com.fde.processor.model.response;

public class TransactionResult {

    private String transactionId;
    private String requestId;
    private String accountId;
    private String transactionType;
    private Double amount;
    private String currency;
    private String status;       // PROCESSED, DUPLICATE, FAILED
    private String failureReason;
    private String processedAt;

    public TransactionResult(String transactionId, String requestId, String accountId,
                              String transactionType, Double amount, String currency,
                              String status, String failureReason, String processedAt) {
        this.transactionId   = transactionId;
        this.requestId       = requestId;
        this.accountId       = accountId;
        this.transactionType = transactionType;
        this.amount          = amount;
        this.currency        = currency;
        this.status          = status;
        this.failureReason   = failureReason;
        this.processedAt     = processedAt;
    }

    // Getters
    public String getTransactionId()   { return transactionId; }
    public String getRequestId()       { return requestId; }
    public String getAccountId()       { return accountId; }
    public String getTransactionType() { return transactionType; }
    public Double getAmount()          { return amount; }
    public String getCurrency()        { return currency; }
    public String getStatus()          { return status; }
    public String getFailureReason()   { return failureReason; }
    public String getProcessedAt()     { return processedAt; }
}
