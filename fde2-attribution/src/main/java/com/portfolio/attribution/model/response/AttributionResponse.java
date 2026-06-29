package com.portfolio.attribution.model.response;

import java.time.Instant;
import java.util.List;

public class AttributionResponse {

    private String requestId;
    private String portfolioId;
    private String valuationDate;
    private Double totalContributionPct;
    private List<GroupContribution> groupContributions;
    private String status;        // VALID, REVIEW_REQUIRED, INVALID_INPUT
    private boolean degraded;     // true if any group used fallback and some were still missing
    private List<String> warnings;
    private String processedAt;

    private AttributionResponse() {}

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final AttributionResponse r = new AttributionResponse();

        public Builder requestId(String v)            { r.requestId = v; return this; }
        public Builder portfolioId(String v)          { r.portfolioId = v; return this; }
        public Builder valuationDate(String v)        { r.valuationDate = v; return this; }
        public Builder totalContributionPct(Double v) { r.totalContributionPct = v; return this; }
        public Builder groupContributions(List<GroupContribution> v) { r.groupContributions = v; return this; }
        public Builder status(String v)               { r.status = v; return this; }
        public Builder degraded(boolean v)            { r.degraded = v; return this; }
        public Builder warnings(List<String> v)       { r.warnings = v; return this; }

        public AttributionResponse build() {
            r.processedAt = Instant.now().toString();
            return r;
        }
    }

    // Getters
    public String getRequestId() { return requestId; }
    public String getPortfolioId() { return portfolioId; }
    public String getValuationDate() { return valuationDate; }
    public Double getTotalContributionPct() { return totalContributionPct; }
    public List<GroupContribution> getGroupContributions() { return groupContributions; }
    public String getStatus() { return status; }
    public boolean isDegraded() { return degraded; }
    public List<String> getWarnings() { return warnings; }
    public String getProcessedAt() { return processedAt; }
}
