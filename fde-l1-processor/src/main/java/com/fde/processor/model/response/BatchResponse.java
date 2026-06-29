package com.fde.processor.model.response;

import java.time.Instant;
import java.util.List;

public class BatchResponse {

    private String batchId;
    private ProcessingSummary summary;
    private List<TransactionResult> results;
    private String processedAt;

    public BatchResponse(String batchId, ProcessingSummary summary, List<TransactionResult> results) {
        this.batchId     = batchId;
        this.summary     = summary;
        this.results     = results;
        this.processedAt = Instant.now().toString();
    }

    public String getBatchId()             { return batchId; }
    public ProcessingSummary getSummary()  { return summary; }
    public List<TransactionResult> getResults() { return results; }
    public String getProcessedAt()         { return processedAt; }
}
