package com.fde.processor.model.request;

public class TransactionRequest {

    // Unique business transaction ID — used for idempotency (L1-FR-03, L1-FR-04)
    private String transactionId;

    // Unique request/idempotency key — secondary duplicate detection key
    private String requestId;

    // Customer/account reference
    private String accountId;

    // CREDIT, DEBIT, REVERSAL
    private String transactionType;

    // Transaction amount
    private Double amount;

    // Currency code (e.g. USD)
    private String currency;

    // Optional: used to reason about ordering
    private Integer sequenceNumber;

    // Getters & Setters
    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }

    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }

    public Double getAmount() { return amount; }
    public void setAmount(Double amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public Integer getSequenceNumber() { return sequenceNumber; }
    public void setSequenceNumber(Integer sequenceNumber) { this.sequenceNumber = sequenceNumber; }
}
