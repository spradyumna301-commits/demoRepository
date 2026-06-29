package com.portfolio.performance.model;

import java.time.Instant;
import java.util.List;

public class DailyReturnResponse {

    private String portfolioId;
    private String valuationDate;
    private Double portfolioReturnPct;
    private Double benchmarkReturnPct;
    private Double excessReturnPct;
    private String status;
    private List<String> reasons;
    private String processedAt;

    private DailyReturnResponse() {}

    public static DailyReturnResponse of(String portfolioId,
                                         String valuationDate,
                                         Double portfolioReturnPct,
                                         Double benchmarkReturnPct,
                                         Double excessReturnPct,
                                         String status,
                                         List<String> reasons) {
        DailyReturnResponse r = new DailyReturnResponse();
        r.portfolioId = portfolioId;
        r.valuationDate = valuationDate;
        r.portfolioReturnPct = portfolioReturnPct;
        r.benchmarkReturnPct = benchmarkReturnPct;
        r.excessReturnPct = excessReturnPct;
        r.status = status;
        r.reasons = reasons;
        r.processedAt = Instant.now().toString();
        return r;
    }

    // Getters
    public String getPortfolioId() { return portfolioId; }
    public String getValuationDate() { return valuationDate; }
    public Double getPortfolioReturnPct() { return portfolioReturnPct; }
    public Double getBenchmarkReturnPct() { return benchmarkReturnPct; }
    public Double getExcessReturnPct() { return excessReturnPct; }
    public String getStatus() { return status; }
    public List<String> getReasons() { return reasons; }
    public String getProcessedAt() { return processedAt; }
}
