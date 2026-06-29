package com.fde.processor.model.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public class BatchRequest {

    private String batchId;

    @NotEmpty(message = "transactions list must not be empty")
    @Valid
    private List<TransactionRequest> transactions;

    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) { this.batchId = batchId; }

    public List<TransactionRequest> getTransactions() { return transactions; }
    public void setTransactions(List<TransactionRequest> transactions) { this.transactions = transactions; }
}
